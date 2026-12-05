package dev.coilix.demo
package repairs

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.context.Provider
import dev.coilix.cqrs.Change
import dev.coilix.cqrs.CommandBus
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandOrigin
import dev.coilix.cqrs.OutcomeEffects

/**
 * The effects of the repair commands, in order: the events go to the [[dev.coilix.demo.repairs.RepairBoard]], then the
 * follow-up commands go through the command bus with the origin of the command as their cause. The bus comes through a
 * `Provider`, because it is built from the command line that these effects belong to.
 */
case class RepairEffects(board: RepairBoard, bus: Provider[CommandBus])
    extends OutcomeEffects[String, WorkshopRecord, RepairOutcome, CommandFailure, RepairDispatch] {

  override def apply(key: String, change: Change[WorkshopRecord], outcome: RepairOutcome[WorkshopRecord])(using
    dispatch: RepairDispatch
  ): EitherIO[CommandFailure, Unit] =
    EitherT.liftF[IO, CommandFailure, Unit](board.post(outcome.events)) >> outcome.followUps.traverse_(sent)

  private def sent(command: RepairCommand)(using dispatch: RepairDispatch): EitherIO[CommandFailure, Unit] =
    EitherT.liftF[IO, CommandFailure, CommandOrigin](dispatch.origin.followUp).flatMap(origin =>
      bus.get().send(command, origin).void
    )
}
