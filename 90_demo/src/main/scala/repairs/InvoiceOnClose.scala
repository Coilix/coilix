package dev.coilix.demo
package repairs

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.cqrs.Change
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.OutcomeEnricher

/** The reaction of the workshop to a repair order that gets closed: the invoice of its work follows as another command. */
case class InvoiceOnClose() extends OutcomeEnricher[String, WorkshopRecord, RepairOutcome, CommandFailure, RepairReader] {

  override def enrich[S <: WorkshopRecord](key: String, change: Change[S], outcome: RepairOutcome[S])(using
    RepairReader
  ): EitherIO[CommandFailure, RepairOutcome[S]] =
    EitherT.rightT[IO, CommandFailure](closedOrder(change).fold(outcome)(order =>
      outcome.thenSend(IssueInvoice(order.id, order.work.size))
    ))

  private def closedOrder(change: Change[WorkshopRecord]): Option[RepairOrder] =
    change.after.collect { case order: RepairOrder if order.status == RepairStatus.Closed && change.differs(statusOf) => order }

  private def statusOf(record: WorkshopRecord): Option[RepairStatus] =
    record match {
      case order: RepairOrder => Some(order.status)
      case _ => None
    }
}
