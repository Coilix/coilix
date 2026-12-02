package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** The memory of the Keycloak server, in bytes. */
case class ServerMemory(total: Long = 0L, used: Long = 0L, free: Long = 0L, freePercentage: Long = 0L) derives DecoderObject
