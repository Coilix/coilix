package dev.coilix.demo
package repairs

import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CreateCommand
import dev.coilix.cqrs.StateType

/** A repair command that creates a record. */
abstract class RepairCreate[S <: WorkshopRecord](using StateType[WorkshopRecord, S])
    extends CreateCommand[String, WorkshopRecord, S, RepairOutcome, CommandFailure, RepairReader]
