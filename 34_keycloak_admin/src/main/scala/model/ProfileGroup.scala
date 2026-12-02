package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.Json

/** A group of attributes of the user profile, shown together in forms (`UPGroup`). */
case class ProfileGroup(
  name:               String,
  displayHeader:      Option[String]    = None,
  displayDescription: Option[String]    = None,
  annotations:        Map[String, Json] = Map.empty
) derives JsonObject
