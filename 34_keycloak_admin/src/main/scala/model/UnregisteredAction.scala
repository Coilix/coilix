package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** A required action Keycloak provides that the realm has not registered yet. */
case class UnregisteredAction(providerId: String, name: String) derives DecoderObject
