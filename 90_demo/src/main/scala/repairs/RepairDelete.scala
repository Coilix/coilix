package dev.coilix.demo
package repairs

import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.DeleteCommand
import dev.coilix.cqrs.StateType

/** A repair command that removes a record. */
abstract class RepairDelete[S <: WorkshopRecord](using StateType[WorkshopRecord, S])
    extends DeleteCommand[String, WorkshopRecord, S, RepairOutcome, CommandFailure, RepairReader]
