package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject
import io.circe.Json

/** A group of attributes of the user profile (`UserProfileAttributeGroupMetadata`). */
case class UserProfileGroupMetadata(
  name:               String,
  displayHeader:      Option[String]    = None,
  displayDescription: Option[String]    = None,
  annotations:        Map[String, Json] = Map.empty
) derives DecoderObject
