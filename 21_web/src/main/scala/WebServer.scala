package dev.coilix.web

import cats.effect.IO
import cats.effect.Ref
import cats.syntax.all.*
import com.comcast.ip4s.Host
import com.comcast.ip4s.Port
import dev.coilix.annotation.Controller
import dev.coilix.annotation.Order
import dev.coilix.annotation.Slf4s
import dev.coilix.common.TypeInfo
import dev.coilix.context.ApplicationContext
import dev.coilix.context.ContextLifecycleListener
import dev.coilix.context.ProxiedBean
import dev.coilix.diagnostics.Health
import dev.coilix.i18n.Translator
import dev.coilix.metrics.Metrics
import dev.coilix.metrics.MetricsExposition
import dev.coilix.security.AccessPolicy
import dev.coilix.security.Authenticator
import org.http4s.HttpApp
import org.http4s.ember.server.EmberServerBuilder

/**
 * Serves the endpoints of the controllers and the management server once the context has started, and stops both when it
 * closes: first readiness goes down, then after `drain-delay` the servers stop taking requests and wait for those in
 * progress up to `shutdown-timeout`.
 *
 * @param settings
 *   the web settings
 * @param readiness
 *   the readiness of the server
 * @param handler
 *   the way of a request to the endpoints, once the context has started
 * @param running
 *   the releases of the running servers
 * @param ports
 *   the ports the servers listen on, by `api` and `management`
 */
@Slf4s
case class WebServer(
  settings:  WebSettings,
  readiness: WebReadiness,
  handler:   Ref[IO, Option[HttpRequest => IO[HttpResponse]]],
  running:   Ref[IO, List[IO[Unit]]],
  ports:     Ref[IO, Map[String, Int]]
) extends ContextLifecycleListener {

  /** The way of a request to the endpoints, without a server, for tests. */
  def application: IO[HttpRequest => IO[HttpResponse]] =
    handler.get.flatMap(_.fold(IO.raiseError(IllegalStateException("The web server has not started")))(IO.pure))

  /** The port of the endpoints, once the server listens. */
  def port: IO[Option[Int]] = ports.get.map(_.get("api"))

  /** The port of the management server, once it listens. */
  def managementPort: IO[Option[Int]] = ports.get.map(_.get("management"))

  override def onContextStarted(context: ApplicationContext): IO[Unit] =
    for {
      pipeline <- IO(pipelineOf(context))
      _        <- handler.set(Some(pipeline.handle))
      _        <- IO.whenA(settings.enabled)(served("api", settings.host, settings.port, appOf(context, pipeline.handle)))
      _        <- IO.whenA(settings.managementEnabled)(
                    served("management", settings.managementHost, settings.managementPort, Http4sBridge.app(managementOf(context).handle))
                  )
    } yield ()

  override def onContextClosing: IO[Unit] = readiness.markStopping *> IO.sleep(settings.drainDelay) *> stop

  /** Stops the servers that still run. */
  def stop: IO[Unit] = running.getAndSet(Nil).flatMap(_.sequence_)

  private def pipelineOf(context: ApplicationContext): WebPipeline = {
    val endpoints = context.createdBeans.flatMap(bean => endpointsOf(bean.instance)).filterNot(settings.disables)
    checked(endpoints, context)
    val router    = WebRouter(
      endpoints,
      context.getBean[CredentialsReader],
      context.getBean[Authenticator],
      context.getBean[AccessPolicy],
      ContextWebBeans(
        context,
        context.getBeansOfType[FallbackErrorConverter].headOption,
        context.getBeanOption[Translator].getOrElse(Translator.untranslated)
      ),
      settings
    )
    endpoints.foreach(endpoint => log.info(s"Serving ${endpoint.route} by ${endpoint.api}.${endpoint.name}"))
    WebPipeline(
      settings,
      ordered(context.getBeansOfType[HttpFilter]),
      router,
      context.getBeanOption[Metrics].getOrElse(Metrics.noop)
    )
  }

  private def endpointsOf(instance: AnyRef): List[Endpoint[?]] = {
    val target = ProxiedBean.unwrap(instance)
    if (!target.getClass.isAnnotationPresent(classOf[Controller])) Nil
    else ControllerEndpoints.of(instance, target.getClass).fold(problem => throw WebSetupException(problem), identity)
  }

  private def checked(endpoints: List[Endpoint[?]], context: ApplicationContext): Unit = {
    val missing  = endpoints.flatMap(endpoint =>
      endpoint.beans.filterNot(present(context, _)).map(info => s"${endpoint.route} needs a bean of ${info.genericType}")
    )
    if (missing.nonEmpty) throw WebSetupException(s"Endpoints need beans the context does not have: ${missing.mkString("; ")}")
    val repeated =
      endpoints.groupBy(_.route).collect { case (route, same) if same.size > 1 => s"$route (${same.map(_.api).mkString(", ")})" }
    if (repeated.nonEmpty) throw WebSetupException(s"Several controllers serve the same route: ${repeated.mkString("; ")}")
  }

  private def present[T](context: ApplicationContext, info: TypeInfo[T]): Boolean = context.getBeanOption[T](using info).isDefined

  private def appOf(context: ApplicationContext, handle: HttpRequest => IO[HttpResponse]): HttpApp[IO] =
    ordered(context.getBeansOfType[HttpMiddleware]).foldRight(Http4sBridge.app(handle))((middleware, app) => middleware.wrap(app))

  private def managementOf(context: ApplicationContext): ManagementRoutes =
    ManagementRoutes(context.getBeanOption[Health], context.getBeanOption[MetricsExposition])

  private def served(name: String, host: String, port: Int, app: HttpApp[IO]): IO[Unit] =
    for {
      address   <-
        IO.fromOption(Host.fromString(host).product(Port.fromInt(port)))(IllegalArgumentException(s"Invalid address $host:$port"))
      allocated <- EmberServerBuilder
                     .default[IO]
                     .withHost(address._1)
                     .withPort(address._2)
                     .withHttpApp(app)
                     .withShutdownTimeout(settings.shutdownTimeout)
                     .build
                     .allocated
      _         <- running.update(_ :+ allocated._2)
      _         <- ports.update(_.updated(name, allocated._1.address.getPort))
      _         <- logF.info(s"The $name server listens on ${allocated._1.address}")
    } yield ()

  private def ordered[A <: AnyRef](beans: List[A]): List[A] =
    beans.sortBy(bean =>
      Option(ProxiedBean.unwrap(bean).getClass.getAnnotation(classOf[Order])).map(_.value).getOrElse(Order.LOWEST_PRECEDENCE)
    )
}

/** Creating the web server. */
object WebServer {

  /** A server that has not started, with its readiness. */
  def create(settings: WebSettings, readiness: WebReadiness): IO[WebServer] =
    (
      Ref.of[IO, Option[HttpRequest => IO[HttpResponse]]](None),
      Ref.of[IO, List[IO[Unit]]](Nil),
      Ref.of[IO, Map[String, Int]](Map.empty)
    ).mapN(WebServer(settings, readiness, _, _, _))
}
