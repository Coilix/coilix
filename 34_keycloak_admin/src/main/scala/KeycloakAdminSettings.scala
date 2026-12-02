package dev.coilix.keycloak.admin

import dev.coilix.config.Environment

/**
 * The settings of the Admin API clients under `coilix.keycloak.admin`.
 *
 * @param clients
 *   the clients by name, each for one Keycloak and one signed-in client
 */
case class KeycloakAdminSettings(clients: Map[String, AdminClientSettings] = Map.empty)

/** Reads [[dev.coilix.keycloak.admin.KeycloakAdminSettings]] from the configuration. */
object KeycloakAdminSettings {

  /** The section of the settings, `coilix.keycloak.admin`. */
  val path: String = "coilix.keycloak.admin"

  /** The settings in `environment`, or none without the section. */
  def from(environment: Environment): KeycloakAdminSettings =
    environment.get[KeycloakAdminSettings](path).getOrElse(KeycloakAdminSettings())
}
