package dev.coilix.demo
package repairs

import dev.coilix.annotation.Registered
import dev.coilix.cqrs.CommandType

/** Issues the invoice of a closed repair order, or counts its items again when it was issued before. */
case class IssueInvoice(order: String, items: Int) extends RepairUpsert[Invoice] {

  override def key(using RepairReader) = s"invoice-$order"

  override def upsert(before: Option[Invoice])(using RepairReader) =
    RepairOutcome.set(Invoice(s"invoice-$order", order, items)).emit(RepairEvent.Invoiced(s"invoice-$order"))
}

/** The type of [[dev.coilix.demo.repairs.IssueInvoice]]. */
@Registered
object IssueInvoice extends CommandType[IssueInvoice, WorkshopRecord]
