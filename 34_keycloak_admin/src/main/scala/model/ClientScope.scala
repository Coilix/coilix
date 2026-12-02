package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * A client scope, a set of protocol mappers and role scopes that clients share (`ClientScopeRepresentation`).
 *
 * @param attributes
 *   the settings of the scope, such as `include.in.token.scope` and `display.on.consent.screen`
 */
case class ClientScope(
  id:              ClientScopeId,
  name:            String,
  description:     Option[String]       = None,
  protocol:        Option[String]       = None,
  attributes:      Map[String, String]  = Map.empty,
  protocolMappers: List[ProtocolMapper] = Nil
) derives DecoderObject
