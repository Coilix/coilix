package dev.coilix.common
package registry
package garage

import dev.coilix.annotation.Registered

@Registered(name = "drill")
object PowerDrill extends Tool {
  override def weight: Int = 5
}
