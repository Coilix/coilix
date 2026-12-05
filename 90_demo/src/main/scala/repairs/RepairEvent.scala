package dev.coilix.demo
package repairs

/** What happened to the records of the workshop, posted on the [[dev.coilix.demo.repairs.RepairBoard]]. */
enum RepairEvent {

  /** A repair order was opened. */
  case Opened(order: String)

  /** A task was added to a repair order. */
  case WorkAdded(order: String, task: String)

  /** A repair order was closed. */
  case Closed(order: String)

  /** A repair order was cancelled. */
  case Cancelled(order: String)

  /** An invoice was issued. */
  case Invoiced(invoice: String)
}
