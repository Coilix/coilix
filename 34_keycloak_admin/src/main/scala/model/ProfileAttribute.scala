package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.Json

/**
 * An attribute of the user profile (`UPAttribute`).
 *
 * @param validations
 *   the validators by name with their settings, such as `length` with `max`
 * @param annotations
 *   hints for the forms, such as `inputType`
 * @param required
 *   who must fill the attribute; absent when it is optional
 * @param permissions
 *   who may view and edit the attribute: `admin` and `user`
 * @param selector
 *   the client scopes that bring the attribute into a form
 */
case class ProfileAttribute(
  name:         String,
  displayName:  Option[String]                 = None,
  validations:  Map[String, Map[String, Json]] = Map.empty,
  annotations:  Map[String, Json]              = Map.empty,
  required:     Option[ProfileRequired]        = None,
  permissions:  Option[ProfilePermissions]     = None,
  selector:     Option[ProfileSelector]        = None,
  group:        Option[String]                 = None,
  multivalued:  Boolean                        = false,
  defaultValue: Option[String]                 = None
) derives JsonObject
