package com.example
package registries

import dev.coilix.annotation.Registered

@Registered(name = "brakes")
object BrakeServicePlan extends ServicePlan {
  override def hours: Int = 3
}
