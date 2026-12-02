package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/** A client scope to create (`ClientScopeRepresentation` of `POST /client-scopes`). */
case class NewClientScope(
  name:            String,
  description:     Option[String]       = None,
  protocol:        String               = "openid-connect",
  attributes:      Map[String, String]  = Map.empty,
  protocolMappers: List[ProtocolMapper] = Nil
) derives EncoderObject
