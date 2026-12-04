package dev.coilix.demo
package workshop

import dev.coilix.annotation.Component
import dev.coilix.annotation.Profile
import dev.coilix.common.registry.RegistryFilter

/** Leaves the tyre change out of [[dev.coilix.demo.workshop.ServicePackages]] in the `dev` profile, whose workshop has no tyre bay. */
@Component
@Profile(Array("dev"))
case class NoTyreBay() extends RegistryFilter[ServicePackage] {

  override def accepts(key: String, element: ServicePackage): Boolean = element != TyreSwapPackage
}
