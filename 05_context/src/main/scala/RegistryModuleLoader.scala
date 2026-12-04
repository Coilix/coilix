package dev.coilix.context

import dev.coilix.annotation.Slf4s
import dev.coilix.common.registry.Registry
import dev.coilix.common.registry.RegistryEntry
import dev.coilix.config.Environment

/**
 * Finds the modules in a registry, by default [[dev.coilix.context.CoilixModules]].
 *
 * A module is skipped when `coilix.modules.<name>.enabled` is `false`, where the name is its key in the registry. Each loaded
 * and each skipped module is logged at `INFO` level. This is the default [[dev.coilix.context.ModuleLoader]], selected when
 * `coilix.context.module-loader` is not set.
 *
 * @param registry
 *   the registry of the modules
 * @param environment
 *   the configuration that can disable modules
 */
@Slf4s
case class RegistryModuleLoader(registry: Registry[CoilixModule], environment: Environment) extends ModuleLoader {

  override def load(): List[RegistryEntry[CoilixModule]] = registry.entries.filter(enabled)

  private def enabled(module: RegistryEntry[CoilixModule]): Boolean = {
    val key       = s"coilix.modules.${module.key}.enabled"
    val isEnabled = environment.get[Boolean](key).getOrElse(true)
    if (isEnabled) log.info(s"Loaded module ${module.key}") else log.info(s"Skipped module ${module.key}, disabled by $key")
    isEnabled
  }
}
