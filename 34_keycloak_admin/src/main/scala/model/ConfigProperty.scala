package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject
import io.circe.Json

/**
 * One setting a provider type accepts, as the admin console shows it (`ConfigPropertyRepresentation`).
 *
 * @param type
 *   the input kind, such as `String`, `boolean` or `List`
 * @param secret
 *   whether the value is a secret that Keycloak masks
 */
case class ConfigProperty(
  name:         String,
  label:        Option[String]             = None,
  helpText:     Option[String]             = None,
  `type`:       Option[ConfigPropertyType] = None,
  defaultValue: Option[Json]               = None,
  options:      List[String]               = Nil,
  secret:       Boolean                    = false,
  required:     Boolean                    = false,
  readOnly:     Boolean                    = false
) derives DecoderObject
