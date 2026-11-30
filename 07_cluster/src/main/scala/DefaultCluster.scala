package dev.coilix.cluster

import cats.effect.IO
import cats.effect.Ref
import cats.effect.Resource
import cats.effect.std.Supervisor
import dev.coilix.annotation.Slf4s
import dev.coilix.common.ResourceIO
import dev.coilix.context.ApplicationContext
import dev.coilix.context.ContextLifecycleListener
import dev.coilix.context.ProxiedBean
import scala.concurrent.duration.FiniteDuration

/**
 * The [[dev.coilix.cluster.Cluster]] of the `cluster` module, created as the `cluster` bean.
 *
 * Once the context has started it collects the [[dev.coilix.cluster.ClusterHandler]] beans and serves them through the
 * transport; when the context starts closing it stops serving, so the other replicas see it as unreachable. Before the start
 * a call to this replica gives `Unreachable`.
 *
 * @param self
 *   this replica
 * @param transport
 *   carries requests between replicas
 * @param dispatcher
 *   the handlers of this replica, once the context has started
 * @param serving
 *   stops serving through the transport, while this replica serves
 * @param supervisor
 *   runs the calls of `tell`
 * @param requestTimeout
 *   the limit of calls that do not give one
 */
@Slf4s
case class DefaultCluster(
  self:           Member,
  transport:      ClusterTransport,
  dispatcher:     Ref[IO, Option[ClusterDispatcher]],
  serving:        Ref[IO, Option[IO[Unit]]],
  supervisor:     Supervisor[IO],
  requestTimeout: FiniteDuration
) extends Cluster
    with ContextLifecycleListener {

  override def members: IO[List[Member]] =
    transport.members.map(reached => (self :: reached.filterNot(_.index == self.index)).sortBy(_.index))

  override def coordinator: IO[Member] = members.map(_.head)

  override def client: ClusterClient = DefaultClusterClient(this, transport, received, supervisor, requestTimeout)

  override def onContextStarted(context: ApplicationContext): IO[Unit] =
    for {
      handlers <- ClusterDispatcher.of(handlersOf(context))
      _        <- dispatcher.set(Some(handlers))
      release  <- transport.serve(self, received).allocated.map(_._2)
      _        <- serving.set(Some(release))
      _        <- logF.info(s"Replica ${self.index} serves ${handlers.handlers.keys.toList.sorted.mkString(", ")}")
    } yield ()

  override def onContextClosing: IO[Unit] = stopServing

  /** Stops serving through the transport; stopping again does nothing. */
  def stopServing: IO[Unit] = serving.getAndSet(None).flatMap(_.getOrElse(IO.unit))

  private def received(request: ClusterRequest): IO[ClusterReply] =
    dispatcher.get.flatMap(_.fold(IO.pure(ClusterReply.Unreachable(s"replica ${self.index} has not started")))(_.dispatch(request)))

  private def handlersOf(context: ApplicationContext): List[ClusterHandler[?, ?]] =
    context.createdBeans.map(bean => ProxiedBean.unwrap(bean.instance)).collect { case handler: ClusterHandler[?, ?] => handler }
}

/** Creation of the [[dev.coilix.cluster.DefaultCluster]]. */
object DefaultCluster {

  /** The cluster of this replica, which stops serving at the latest when the resource is released. */
  def resource(identity: ReplicaIdentity, transport: ClusterTransport, settings: ClusterSettings): ResourceIO[DefaultCluster] =
    for {
      supervisor <- Supervisor[IO](await = false)
      dispatcher <- Resource.eval(Ref.of[IO, Option[ClusterDispatcher]](None))
      serving    <- Resource.eval(Ref.of[IO, Option[IO[Unit]]](None))
      cluster    <-
        Resource.make(IO.pure(DefaultCluster(identity.self, transport, dispatcher, serving, supervisor, settings.requestTimeout)))(
          _.stopServing
        )
    } yield cluster
}
