package dev.coilix.demo
package repairs

/** A record of the workshop kept by the repair command line: a [[dev.coilix.demo.repairs.RepairOrder]] or an [[dev.coilix.demo.repairs.Invoice]]. */
trait WorkshopRecord {

  /** The key of the record. */
  def id: String
}
