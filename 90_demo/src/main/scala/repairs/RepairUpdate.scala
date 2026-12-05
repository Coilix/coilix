package dev.coilix.demo
package repairs

import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.StateType
import dev.coilix.cqrs.UpdateCommand

/** A repair command that changes an existing record. */
abstract class RepairUpdate[S <: WorkshopRecord](using StateType[WorkshopRecord, S])
    extends UpdateCommand[String, WorkshopRecord, S, RepairOutcome, CommandFailure, RepairReader]
