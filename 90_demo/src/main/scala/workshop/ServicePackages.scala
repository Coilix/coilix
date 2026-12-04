package dev.coilix.demo
package workshop

import dev.coilix.annotation.Registered
import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.Registry

/**
 * The registry of the service packages: every [[dev.coilix.demo.workshop.ServicePackage]] annotated with `@Registered`, named
 * by its simple name without `Package` in kebab case, such as `basic-service` for `BasicServicePackage`. A workshop that does
 * not offer a package leaves it out with a [[dev.coilix.common.registry.RegistryFilter]] bean, such as
 * [[dev.coilix.demo.workshop.NoTyreBay]].
 */
@Registered
object ServicePackages extends Registry[ServicePackage](KeyBuilder.kebabCase("Package"))
