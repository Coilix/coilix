package com.example
package registries

import dev.coilix.annotation.Registered
import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.Registry

@Registered
object ServicePlans extends Registry[ServicePlan](KeyBuilder.kebabCase("Plan")) {
  def totalHours(keys: List[String]): Int = keys.flatMap(get).map(_.hours).sum
}
