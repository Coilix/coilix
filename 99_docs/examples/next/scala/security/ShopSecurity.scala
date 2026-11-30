package com.example
package security

import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.security.RoleCatalog

@Configuration
final class ShopSecurity {
  @Bean
  def shopRoles(): RoleCatalog = RoleCatalog(ShopRole.values.toList)
}
