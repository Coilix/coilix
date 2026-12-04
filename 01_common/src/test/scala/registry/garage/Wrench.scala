package dev.coilix.common
package registry
package garage

import dev.coilix.annotation.Registered

@Registered
object Wrench extends Tool {
  override def weight: Int = 2
}
