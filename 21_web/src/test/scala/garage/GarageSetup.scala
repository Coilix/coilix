package dev.coilix.web
package garage

import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.security.RoleCatalog

/** The roles of the test garage. */
@Configuration
final class GarageSetup {
  @Bean
  def garageRoles(): RoleCatalog = RoleCatalog(GarageRole.values.toList)
}
