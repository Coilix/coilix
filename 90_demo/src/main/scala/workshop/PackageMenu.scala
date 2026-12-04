package dev.coilix.demo
package workshop

import dev.coilix.annotation.Service

/** The menu of fixed-price services that the service desk shows to customers, from [[dev.coilix.demo.workshop.ServicePackages]]. */
@Service
case class PackageMenu() {

  /** The names of the packages the workshop offers, sorted. */
  def offered: List[String] = ServicePackages.keys

  /** The hours of work of the packages with the names, ignoring names the workshop does not offer. */
  def hours(names: List[String]): Int = names.flatMap(ServicePackages.get).map(_.hours).sum
}
