package dev.coilix.boot
package modules

import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.RegistryEntry
import dev.coilix.context.CoilixModule
import dev.coilix.context.ModuleLoader

final class FixedModuleLoader(modules: List[RegistryEntry[CoilixModule]]) extends ModuleLoader {
  override def load(): List[RegistryEntry[CoilixModule]] = modules
}

object FixedModuleLoader {
  def named(modules: List[CoilixModule]): List[RegistryEntry[CoilixModule]] =
    modules.map(module => RegistryEntry(KeyBuilder.kebabCase("Module").keyOf(module.getClass.getSimpleName), module))
}
