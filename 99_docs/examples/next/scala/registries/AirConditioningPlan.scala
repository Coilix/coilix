package com.example
package registries

import dev.coilix.annotation.Registered

@Registered
object AirConditioningPlan extends ServicePlan {
  override def hours: Int = 2
}
