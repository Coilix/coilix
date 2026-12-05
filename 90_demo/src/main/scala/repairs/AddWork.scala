package dev.coilix.demo
package repairs

import dev.coilix.annotation.Registered
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandType

/** Adds a task to an open repair order; the order returned as it is becomes the outcome by the conversion of its type. */
case class AddWork(id: String, task: String) extends RepairUpdate[RepairOrder] {

  override def key(using RepairReader) = id

  override def update(order: RepairOrder)(using RepairReader) =
    if (order.status == RepairStatus.Closed) fail(CommandFailure.Rejected(RepairMessages.closedOrder(order)))
    else if (order.work.contains(task)) order
    else RepairOutcome.set(order.copy(work = order.work :+ task)).emit(RepairEvent.WorkAdded(id, task))
}

/** The type of [[dev.coilix.demo.repairs.AddWork]]. */
@Registered
object AddWork extends CommandType[AddWork, WorkshopRecord]
