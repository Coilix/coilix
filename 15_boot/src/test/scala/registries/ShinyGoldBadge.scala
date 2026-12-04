package dev.coilix.boot
package registries

import dev.coilix.annotation.Registered

@Registered(name = "gold")
object ShinyGoldBadge extends Badge {
  override def points: Int = 4
}
