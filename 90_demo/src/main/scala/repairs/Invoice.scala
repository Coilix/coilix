package dev.coilix.demo
package repairs

/**
 * The invoice of a closed repair order, issued by a follow-up command.
 *
 * @param order
 *   the key of the repair order
 * @param items
 *   the number of tasks invoiced
 */
case class Invoice(id: String, order: String, items: Int) extends WorkshopRecord
