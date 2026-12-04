package com.example
package registries

import dev.coilix.annotation.Registered

@Registered
object OilChangePlan extends ServicePlan {
  override def hours: Int = 1
}
