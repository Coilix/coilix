package dev.coilix.boot

import cats.effect.ExitCode
import cats.effect.IO
import cats.effect.Resource
import cats.effect.unsafe.IORuntime
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.common.ResourceIO
import dev.coilix.concurrency.CatsEffectSettings
import dev.coilix.concurrency.FatalErrorHandler
import dev.coilix.concurrency.FatalErrors
import dev.coilix.context.RegisteredBean
import dev.coilix.context.ResourceT
import scala.reflect.ClassTag

/**
 * Starts an application in `IO`, as [[dev.coilix.boot.CoilixIOApp]] does.
 *
 * The context is a `Resource`: it is built with the given runtime registered as the `ioRuntime` bean, so the beans of the
 * concurrency module do not create a runtime of their own, its [[dev.coilix.context.ContextLifecycleListener]] beans start in
 * `IO` when it is acquired, and it shuts down in `IO` when the resource is released, also when the fiber is cancelled or a
 * listener fails to start. The [[dev.coilix.boot.RunnerInvoker]] of the application calls the runners between
 * [[dev.coilix.events.ContextReady]] and [[dev.coilix.events.ApplicationStarted]], by default in the order of
 * [[dev.coilix.boot.OrderedRunner.all]]: an [[dev.coilix.boot.IOApplicationRunner]] as its `IO`, any other runner in
 * `IO.blocking`. Nothing in the start runs `IO` outside the fiber of the application. A failing runner is published as [[dev.coilix.events.ApplicationFailed]] and fails the start after the context
 * closes.
 */
@Slf4s
object CoilixIOStartup {

  private val runtimeBeanName = "ioRuntime"

  /**
   * The context of application `T`, built with `runtime` as its `ioRuntime` bean, without running the runners. While the
   * resource is in use, the [[dev.coilix.concurrency.FatalErrorHandler]] of the context is the default uncaught exception
   * handler of the process, so a fatal error in any thread ends the application.
   *
   * @tparam T
   *   the class annotated with `@CoilixApplication`
   * @return
   *   the started application, or the [[dev.coilix.boot.StartupError]] of the [[dev.coilix.boot.CoilixApplicationRunner]]
   */
  def application[T: ClassTag](args: List[String], runtime: IORuntime): ResourceT[StartupError, StartedApplication] =
    CoilixApplicationRunner.default
      .start[T](args, List(RegisteredBean.of[IORuntime](runtimeBeanName, runtime)))
      .semiflatTap(application => Resource.eval(application.context.start))
      .semiflatTap(application => fatalErrorsOf(application))

  /**
   * Starts application `T`, runs its runners and then, unless `coilix.cats-effect.exit-after-runners` is `true`, runs until it
   * is cancelled. The context closes before the returned `IO` completes.
   *
   * @tparam T
   *   the class annotated with `@CoilixApplication`
   * @return
   *   [[cats.effect.ExitCode.Success]] after the context closes, or [[cats.effect.ExitCode.Error]] after logging the
   *   [[dev.coilix.boot.StartupError]] of an application that cannot start; a defect in the start or a failure of a runner fails
   *   the `IO`
   */
  def run[T: ClassTag](args: List[String], runtime: IORuntime): IO[ExitCode] =
    application[T](
      args,
      runtime
    ).value.use(_.fold(failed, application => runners(application) *> awaited(application).as(ExitCode.Success)))

  /**
   * Runs the runners of `application` between the startup events, as [[run]] does.
   *
   * @return
   *   an `IO` that fails with the failure of a runner or of a listener of the startup events
   */
  def runners(application: StartedApplication): IO[Unit] =
    StartupEvents.around(application.context)(application.invoker.invoke(application.context, application.arguments))

  private def failed(error: StartupError): IO[ExitCode] =
    logF.error(s"The application cannot start: ${error.message}").as(ExitCode.Error)

  private def fatalErrorsOf(application: StartedApplication): ResourceIO[Unit] =
    application.context.getBeanOption[FatalErrorHandler].fold(Resource.unit[IO])(handler =>
      Resource.make(IO(installed(handler)))(previous => IO(restored(previous))).void
    )

  private def installed(handler: FatalErrorHandler): Option[Thread.UncaughtExceptionHandler] = {
    val previous = Option(Thread.getDefaultUncaughtExceptionHandler)
    Thread.setDefaultUncaughtExceptionHandler(FatalErrors.uncaughtExceptionHandler(handler))
    previous
  }

  /** Restores the previous default handler; `null`, the value of the JDK for none, when there was none. */
  @SuppressWarnings(Array("org.wartremover.warts.Null"))
  private def restored(previous: Option[Thread.UncaughtExceptionHandler]): Unit =
    Thread.setDefaultUncaughtExceptionHandler(previous.orNull)

  private def awaited(application: StartedApplication): IO[Unit] =
    if (settingsOf(application).exitAfterRunners) IO.unit else IO.never

  private def settingsOf(application: StartedApplication): CatsEffectSettings =
    application.context.getBeanOption[CatsEffectSettings].getOrElse(CatsEffectSettings())
}
