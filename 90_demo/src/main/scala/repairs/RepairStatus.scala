package dev.coilix.demo
package repairs

/** Whether the work on a repair order goes on. */
enum RepairStatus {

  /** Work can be added. */
  case Open

  /** The work is done and invoiced. */
  case Closed
}
