package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** A theme of the Keycloak server with its languages. */
case class ServerTheme(name: String, locales: List[String] = Nil) derives DecoderObject
