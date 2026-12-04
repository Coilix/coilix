package dev.coilix.context

import dev.coilix.annotation.Registered
import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.Registry
import dev.coilix.common.registry.RegistryPhase

/**
 * The registry of modules: every [[dev.coilix.context.CoilixModule]] annotated with `@Registered`, named by its simple name
 * without `Module` in kebab case, such as `keycloak-admin` for `KeycloakAdminModule`. The name is the one in the
 * `coilix.modules.<name>.enabled` key. The startup initializes it before the context is built, because the modules add
 * the beans of the context.
 */
@Registered
object CoilixModules extends Registry[CoilixModule](KeyBuilder.kebabCase("Module")) {

  override def phase: RegistryPhase = RegistryPhase.Bootstrap
}
