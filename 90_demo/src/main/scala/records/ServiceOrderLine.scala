package dev.coilix.demo
package records

import dev.coilix.json.JsonObject

/** A part or work of a [[dev.coilix.demo.records.ServiceOrder]]. */
case class ServiceOrderLine(part: String, quantity: Int, price: BigDecimal) derives JsonObject {

  /** The price of all pieces. */
  def total: BigDecimal = price * quantity
}
