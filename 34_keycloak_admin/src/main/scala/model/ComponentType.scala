package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject
import io.circe.Json

/** An implementation a component can use, with the settings it accepts (`ComponentTypeRepresentation`). */
case class ComponentType(
  id:               String,
  helpText:         Option[String]       = None,
  properties:       List[ConfigProperty] = Nil,
  clientProperties: List[ConfigProperty] = Nil,
  metadata:         Map[String, Json]    = Map.empty
) derives DecoderObject
