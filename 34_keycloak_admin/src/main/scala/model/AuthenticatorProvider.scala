package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** An authenticator, form or form action Keycloak offers for flows. */
case class AuthenticatorProvider(id: String, displayName: Option[String] = None, description: Option[String] = None)
    derives DecoderObject
