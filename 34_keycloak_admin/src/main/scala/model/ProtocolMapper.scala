package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A protocol mapper of a client or client scope, which puts a value into tokens (`ProtocolMapperRepresentation`). A new mapper
 * has no id; a changed one is sent with the id read from Keycloak.
 *
 * @param protocol
 *   `openid-connect` or `saml`
 * @param protocolMapper
 *   the id of the mapper type, such as `oidc-usermodel-attribute-mapper`
 * @param config
 *   the settings of the mapper type, such as `claim.name` and `access.token.claim`
 */
case class ProtocolMapper(
  id:             Option[String]      = None,
  name:           String,
  protocol:       Protocol            = Protocol.OpenIdConnect,
  protocolMapper: String,
  config:         Map[String, String] = Map.empty
) derives JsonObject
