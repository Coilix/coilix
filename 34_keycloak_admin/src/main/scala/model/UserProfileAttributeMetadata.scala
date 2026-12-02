package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject
import io.circe.Json

/**
 * One attribute of the user profile as it applies to one user (`UserProfileAttributeMetadata`).
 *
 * @param annotations
 *   free annotations, such as `inputType`
 * @param validators
 *   the configuration of each validator by its name
 */
case class UserProfileAttributeMetadata(
  name:         String,
  displayName:  Option[String]                 = None,
  required:     Boolean                        = false,
  readOnly:     Boolean                        = false,
  annotations:  Map[String, Json]              = Map.empty,
  validators:   Map[String, Map[String, Json]] = Map.empty,
  group:        Option[String]                 = None,
  multivalued:  Boolean                        = false,
  defaultValue: Option[String]                 = None
) derives DecoderObject
