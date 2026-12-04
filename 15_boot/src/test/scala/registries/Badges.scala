package dev.coilix.boot
package registries

import dev.coilix.annotation.Registered
import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.Registry
import dev.coilix.common.registry.RegistryContext

@Registered
object Badges extends Registry[Badge](KeyBuilder.kebabCase("Badge")) {
  override protected def loadFilter(context: RegistryContext): Badge => Boolean =
    badge => badge != ShinyGoldBadge || context.property("badges.shiny").contains("true")
}
