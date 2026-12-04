package dev.coilix.boot
package registries

import dev.coilix.annotation.Registered

@Registered
object GoldBadge extends Badge {
  override def points: Int = 3
}
