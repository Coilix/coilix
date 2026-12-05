package dev.coilix.demo
package repairs

import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CqrsCommand

/** A command of the repair command line with any type of record. */
type RepairCommand = CqrsCommand[String, WorkshopRecord, ? <: WorkshopRecord, RepairOutcome, CommandFailure, RepairReader]
