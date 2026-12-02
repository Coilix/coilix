package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.Json

/**
 * A client type, which presets and fixes settings of the clients that name it (`ClientTypeRepresentation`).
 *
 * @param parent
 *   the type whose settings this one extends
 * @param config
 *   the settings by name, each with whether clients can change it and its value
 */
case class ClientType(
  name:     String,
  provider: String,
  parent:   Option[String]    = None,
  config:   Map[String, Json] = Map.empty
) derives JsonObject
