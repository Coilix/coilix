package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject
import io.circe.Decoder

/**
 * The number of sessions of a client of a realm, as the admin console shows them.
 *
 * @param id
 *   the id of the client
 * @param active
 *   the number of its active user sessions
 * @param offline
 *   the number of its offline sessions
 */
case class ClientSessionStats(id: String, clientId: String, active: Long = 0, offline: Long = 0)

/** Reads [[dev.coilix.keycloak.admin.model.ClientSessionStats]], whose counts Keycloak writes as text. */
object ClientSessionStats {

  /** The counts read from text, zero when missing. */
  given DecoderObject[ClientSessionStats] = DecoderObject.instance(Decoder[Map[String, String]].map { fields =>
    ClientSessionStats(
      fields.getOrElse("id", ""),
      fields.getOrElse("clientId", ""),
      fields.get("active").flatMap(_.toLongOption).getOrElse(0L),
      fields.get("offline").flatMap(_.toLongOption).getOrElse(0L)
    )
  })
}
