package dev.coilix.demo
package records

/** How far a [[dev.coilix.demo.records.ServiceOrder]] is. */
enum ServiceOrderStatus {

  /** The vehicle waits or is worked on. */
  case Open

  /** The vehicle is ready. */
  case Completed
}
