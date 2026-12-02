package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** A type of identity provider mapper with its settings (`IdentityProviderMapperTypeRepresentation`). */
case class MapperType(
  id:         String,
  name:       String,
  category:   Option[String]       = None,
  helpText:   Option[String]       = None,
  properties: List[ConfigProperty] = Nil
) derives DecoderObject
