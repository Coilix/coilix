package dev.coilix.security

import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.config.ConfigurationException
import dev.coilix.config.Environment

/**
 * The beans of the security model: `securitySettings`, `permissionIndex` from the [[dev.coilix.security.RoleCatalog]] beans,
 * and `permissionResolver`, `accessPolicy` and `authenticator`, each unless the application has its own bean of the type.
 */
@Configuration
final class SecurityConfiguration {

  /** The settings under `coilix.security`, or the defaults in a context without an environment. */
  @Bean
  def securitySettings(environment: Option[Environment]): SecuritySettings =
    environment.fold(SecuritySettings())(SecuritySettings.from)

  /**
   * The roles of the application from every [[dev.coilix.security.RoleCatalog]] bean.
   *
   * @throws dev.coilix.config.ConfigurationException
   *   if two roles of the same source have the same name, which stops the startup
   */
  @Bean
  def permissionIndex(catalogs: List[RoleCatalog]): PermissionIndex =
    PermissionIndex.of(catalogs).fold(problem => throw ConfigurationException(problem), identity)

  /** The permissions of the roles of a principal, unless the application has its own resolver. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[PermissionResolver]))
  def permissionResolver(index: PermissionIndex, settings: SecuritySettings): RolePermissionResolver =
    RolePermissionResolver(index, settings.clientId)

  /** The decisions on access rules, unless the application has its own policy. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[AccessPolicy]))
  def accessPolicy(index: PermissionIndex, resolver: PermissionResolver, settings: SecuritySettings): DefaultAccessPolicy =
    DefaultAccessPolicy(index, resolver, settings.clientId)

  /** The authenticator that refuses every credentials, unless an identity module or the application provides one. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[Authenticator]))
  def authenticator(): NoAuthenticator = NoAuthenticator()
}
