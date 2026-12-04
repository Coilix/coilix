package dev.coilix.demo
package workshop

/** A fixed-price service the workshop offers, found in [[dev.coilix.demo.workshop.ServicePackages]]. */
trait ServicePackage {

  /** The hours of work the package takes. */
  def hours: Int
}
