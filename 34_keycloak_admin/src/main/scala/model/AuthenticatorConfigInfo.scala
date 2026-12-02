package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** The settings an authenticator accepts (`AuthenticatorConfigInfoRepresentation`). */
case class AuthenticatorConfigInfo(
  name:       Option[String]       = None,
  providerId: Option[String]       = None,
  helpText:   Option[String]       = None,
  properties: List[ConfigProperty] = Nil
) derives DecoderObject
