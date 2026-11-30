package dev.coilix.security

/**
 * The roles of the application, registered as a bean so that the [[dev.coilix.security.PermissionIndex]] knows them:
 *
 * ```scala
 * @Bean
 * def shopRoles(): RoleCatalog = RoleCatalog(ShopRole.values.toList)
 * ```
 *
 * @param roles
 *   the roles, whose names must not repeat within their source
 */
case class RoleCatalog(roles: List[Role])
