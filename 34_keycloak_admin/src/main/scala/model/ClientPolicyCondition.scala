package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.Json

/**
 * A condition of a client policy, such as `client-access-type` (`ClientPolicyConditionRepresentation`).
 *
 * @param configuration
 *   the settings of the condition as Keycloak writes them, such as `type` with a list of access types
 */
case class ClientPolicyCondition(condition: String, configuration: Map[String, Json] = Map.empty) derives JsonObject
