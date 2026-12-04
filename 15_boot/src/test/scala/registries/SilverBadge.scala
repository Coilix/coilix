package dev.coilix.boot
package registries

import dev.coilix.annotation.Registered

@Registered
object SilverBadge extends Badge {
  override def points: Int = 2
}
