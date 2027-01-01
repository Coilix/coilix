package dev.coilix.testkit
package effects
package ioapp

import cats.effect.IO
import dev.coilix.boot.ApplicationArguments
import dev.coilix.boot.OrderedRunnerInvoker
import dev.coilix.boot.RunnerInvoker
import dev.coilix.context.ApplicationContext

final class AnnouncingRunnerInvoker extends RunnerInvoker {

  override def invoke(context: ApplicationContext, arguments: ApplicationArguments): IO[Unit] =
    IO(IOAppJournal.record("runners announced")) *> OrderedRunnerInvoker().invoke(context, arguments)
}
