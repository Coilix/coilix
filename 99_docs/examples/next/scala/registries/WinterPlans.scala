package com.example
package registries

import dev.coilix.annotation.Component
import dev.coilix.annotation.Profile
import dev.coilix.common.registry.RegistryFilter

@Component
@Profile(Array("winter"))
case class WinterPlans() extends RegistryFilter[ServicePlan] {
  override def accepts(key: String, element: ServicePlan): Boolean = key != "air-conditioning"
}
