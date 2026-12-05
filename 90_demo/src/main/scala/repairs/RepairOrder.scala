package dev.coilix.demo
package repairs

/**
 * A repair of a vehicle for a customer.
 *
 * @param work
 *   the tasks done so far, in order
 */
case class RepairOrder(id: String, vin: String, customer: String, work: List[String], status: RepairStatus) extends WorkshopRecord
