package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.Json

/**
 * An executor of a client profile, such as `pkce-enforcer` (`ClientPolicyExecutorRepresentation`).
 *
 * @param configuration
 *   the settings of the executor as Keycloak writes them, such as `auto-configure`
 */
case class ClientPolicyExecutor(executor: String, configuration: Map[String, Json] = Map.empty) derives JsonObject
