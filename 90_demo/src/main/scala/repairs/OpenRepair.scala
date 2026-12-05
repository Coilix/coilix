package dev.coilix.demo
package repairs

import dev.coilix.annotation.Registered
import dev.coilix.common.validation.Validator
import dev.coilix.common.validation.Violation
import dev.coilix.cqrs.CommandType

/** Opens a repair order of the vehicle `vin` for `customer`; a key that already has an order fails the command. */
case class OpenRepair(id: String, vin: String, customer: String) extends RepairCreate[RepairOrder] {

  override def key(using RepairReader) = id

  override def violations: List[Violation] = OpenRepair.validator.violations(this)

  override def create(using RepairReader) =
    RepairOutcome.set(RepairOrder(id, vin, customer, Nil, RepairStatus.Open)).emit(RepairEvent.Opened(id))
}

/** The type of [[dev.coilix.demo.repairs.OpenRepair]] and its rules. */
@Registered
object OpenRepair extends CommandType[OpenRepair, WorkshopRecord] {

  /** The rules of the command. */
  val validator: Validator[OpenRepair] =
    Validator[OpenRepair].test(_.vin.length == 17)(RepairMessages.badVin).test(_.customer.nonEmpty)(RepairMessages.noCustomer)
}
