package dev.coilix.demo
package repairs

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate
import dev.coilix.common.validation.Violation

/** The messages of the repair commands, with keys under `repairs`. */
@Registered
object RepairMessages extends MessageCatalog("repairs") {

  /** The VIN of a new repair order does not have 17 characters. */
  val badVin: Violation = Violation("The VIN must have 17 characters")

  /** A new repair order has no customer. */
  val noCustomer: Violation = Violation("The repair order needs a customer")

  /** The repair order is closed, so its work cannot change. */
  val closedOrder: MessageTemplate[RepairOrder] = MessageTemplate[RepairOrder]("The repair order %s is closed")(_.id)

  /** The repair order has no work to invoice. */
  val noWork: MessageTemplate[RepairOrder] = MessageTemplate[RepairOrder]("The repair order %s has no work yet")(_.id)
}
