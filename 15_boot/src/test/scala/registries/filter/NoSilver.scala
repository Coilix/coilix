package dev.coilix.boot
package registries
package filter

import dev.coilix.annotation.Component
import dev.coilix.common.registry.RegistryFilter

@Component
case class NoSilver() extends RegistryFilter[Badge] {
  override def accepts(key: String, element: Badge): Boolean = key != "silver"
}
