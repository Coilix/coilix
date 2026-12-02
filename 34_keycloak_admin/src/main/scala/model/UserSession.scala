package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * A session of a user (`UserSessionRepresentation`).
 *
 * @param start
 *   when the session started, in epoch milliseconds
 * @param lastAccess
 *   when the session was last used, in epoch milliseconds
 * @param clients
 *   the clients of the session: client name by internal id
 */
case class UserSession(
  id:            String,
  username:      String,
  userId:        UserId,
  ipAddress:     Option[String]      = None,
  start:         Long                = 0L,
  lastAccess:    Long                = 0L,
  rememberMe:    Boolean             = false,
  clients:       Map[String, String] = Map.empty,
  transientUser: Boolean             = false
) derives DecoderObject
