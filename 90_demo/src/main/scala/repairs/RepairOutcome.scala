package dev.coilix.demo
package repairs

import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.Outcome
import dev.coilix.cqrs.Step
import scala.language.implicitConversions

/**
 * The outcome of the repair commands: the record after the command, the events to post and the commands to send after the
 * record is saved.
 */
case class RepairOutcome[+S](after: Option[S], events: List[RepairEvent] = Nil, followUps: List[RepairCommand] = Nil)
    extends Outcome[S] {

  /** The outcome that also posts `event`. */
  def emit(event: RepairEvent): RepairOutcome[S] = copy(events = events :+ event)

  /** The outcome that also sends `command` after the record is saved. */
  def thenSend(command: RepairCommand): RepairOutcome[S] = copy(followUps = followUps :+ command)
}

/** Builds outcomes and lets a repair command return a bare record. */
object RepairOutcome {

  /** The outcome that keeps `record`. */
  def set[S](record: S): RepairOutcome[S] = RepairOutcome(Some(record))

  /** The outcome that removes the record. */
  val removed: RepairOutcome[Nothing] = RepairOutcome(None)

  /** A record returned by a repair command as the outcome that keeps it. */
  implicit def fromRecord[S <: WorkshopRecord](record: S): Step[CommandFailure, RepairOutcome[S]] = Step.pure(set(record))
}
