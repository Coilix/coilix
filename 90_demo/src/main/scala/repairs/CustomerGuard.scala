package dev.coilix.demo
package repairs

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.cqrs.AccessGuard
import dev.coilix.cqrs.AnyCommand
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandOrigin

/** Lets a customer change only their own repair orders and nothing else of the workshop; staff may change everything. */
case class CustomerGuard() extends AccessGuard[String, WorkshopRecord, CommandFailure, RepairReader] {

  override def check(command: AnyCommand, key: String, before: Option[WorkshopRecord], origin: CommandOrigin)(using
    reader: RepairReader
  ): EitherIO[CommandFailure, Unit] =
    if (reader.customer.forall(customer => before.forall(owns(customer, _)))) EitherT.rightT[IO, CommandFailure](())
    else EitherT.leftT[IO, Unit](CommandFailure.Forbidden(key))

  private def owns(customer: String, record: WorkshopRecord): Boolean =
    record match {
      case order: RepairOrder => order.customer == customer
      case _ => false
    }
}
