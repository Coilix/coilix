package dev.coilix.security

import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.config.ConfigurationException

/**
 * The beans of the security model: `permissionIndex` from the [[dev.coilix.security.RoleCatalog]] beans,
 * and `permissionResolver`, `accessPolicy` and `authenticator`, each unless the application has its own bean of the type.
 */
@Configuration
final class SecurityConfiguration {

  /**
   * The roles of the application from every [[dev.coilix.security.RoleCatalog]] bean.
   *
   * @throws dev.coilix.config.ConfigurationException
   *   if two roles have the same name, which stops the startup
   */
  @Bean
  def permissionIndex(catalogs: List[RoleCatalog]): PermissionIndex =
    PermissionIndex.of(catalogs).fold(problem => throw ConfigurationException(problem), identity)

  /** The permissions of the roles of a principal, unless the application has its own resolver. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[PermissionResolver]))
  def permissionResolver(index: PermissionIndex): RolePermissionResolver = RolePermissionResolver(index)

  /** The decisions on access rules, unless the application has its own policy. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[AccessPolicy]))
  def accessPolicy(index: PermissionIndex, resolver: PermissionResolver): DefaultAccessPolicy =
    DefaultAccessPolicy(index, resolver)

  /** The authenticator that refuses every credentials, unless an identity module or the application provides one. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[Authenticator]))
  def authenticator(): NoAuthenticator = NoAuthenticator()
}
