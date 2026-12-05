package dev.coilix.demo
package repairs

import dev.coilix.annotation.Registered
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandType

/** Closes a repair order with work done; the [[dev.coilix.demo.repairs.InvoiceOnClose]] reaction then issues its invoice. */
case class CloseRepair(id: String) extends RepairUpdate[RepairOrder] {

  override def key(using RepairReader) = id

  override def update(order: RepairOrder)(using RepairReader) =
    if (order.work.isEmpty) fail(CommandFailure.Rejected(RepairMessages.noWork(order)))
    else RepairOutcome.set(order.copy(status = RepairStatus.Closed)).emit(RepairEvent.Closed(id))
}

/** The type of [[dev.coilix.demo.repairs.CloseRepair]]. */
@Registered
object CloseRepair extends CommandType[CloseRepair, WorkshopRecord]
