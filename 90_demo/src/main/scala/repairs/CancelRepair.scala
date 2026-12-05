package dev.coilix.demo
package repairs

import dev.coilix.annotation.Registered
import dev.coilix.cqrs.CommandErrors
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandType

/** Cancels an open repair order by removing it; cancelling an order that is not there changes nothing. */
case class CancelRepair(id: String) extends RepairDelete[RepairOrder] {

  override def key(using RepairReader) = id

  override def delete(order: RepairOrder)(using RepairReader) =
    if (order.status == RepairStatus.Closed) fail(CommandFailure.Rejected(RepairMessages.closedOrder(order)))
    else RepairOutcome.removed.emit(RepairEvent.Cancelled(id))

  override def whenMissing(key: String)(using context: RepairReader, errors: CommandErrors[String, CommandFailure]) =
    RepairOutcome.removed
}

/** The type of [[dev.coilix.demo.repairs.CancelRepair]]. */
@Registered
object CancelRepair extends CommandType[CancelRepair, WorkshopRecord]
