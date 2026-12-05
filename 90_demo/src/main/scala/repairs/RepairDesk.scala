package dev.coilix.demo
package repairs

import cats.effect.IO
import dev.coilix.annotation.Service
import dev.coilix.cqrs.CommandBus
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandOrigin
import dev.coilix.cqrs.CommandSource
import dev.coilix.cqrs.CqrsCommand
import dev.coilix.cqrs.Processed
import dev.coilix.security.Principal

/** The desk where staff and customers send repair commands, each through the command bus with an origin of its own. */
@Service
case class RepairDesk(bus: CommandBus) {

  /** Sends `command` for `principal`, `None` for the staff of the workshop. */
  def send[S <: WorkshopRecord](
    command:   CqrsCommand[String, WorkshopRecord, S, RepairOutcome, CommandFailure, RepairReader],
    principal: Option[Principal] = None
  ): IO[Either[CommandFailure, Processed[String, S, RepairOutcome[S]]]] =
    CommandOrigin.of(principal, CommandSource.Code).flatMap(origin => bus.send(command, origin).value)
}
