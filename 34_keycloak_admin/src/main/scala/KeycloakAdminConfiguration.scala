package dev.coilix.keycloak.admin

import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment
import dev.coilix.keycloak.KeycloakMetrics

/** The beans of the keycloak-admin module: the settings from `coilix.keycloak.admin` and the named clients. */
@Configuration
final class KeycloakAdminConfiguration {

  /** The settings under `coilix.keycloak.admin`. */
  @Bean
  def keycloakAdminSettings(environment: Option[Environment]): KeycloakAdminSettings =
    environment.fold(KeycloakAdminSettings())(KeycloakAdminSettings.from)

  /** A client for each entry of `coilix.keycloak.admin.clients`, closed with the context. */
  @Bean
  def keycloakAdminClients(settings: KeycloakAdminSettings, metrics: KeycloakMetrics): ResourceIO[KeycloakAdminClients] =
    KeycloakAdminClients.resource(settings, metrics)
}
