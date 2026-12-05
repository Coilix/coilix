package dev.coilix.demo
package repairs

import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.StateType
import dev.coilix.cqrs.UpsertCommand

/** A repair command that handles a record that may not exist yet. */
abstract class RepairUpsert[S <: WorkshopRecord](using StateType[WorkshopRecord, S])
    extends UpsertCommand[String, WorkshopRecord, S, RepairOutcome, CommandFailure, RepairReader]
