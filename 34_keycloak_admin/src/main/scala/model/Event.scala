package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * A user event of a realm, such as a sign-in (`EventRepresentation`).
 *
 * @param time
 *   when it happened, in epoch milliseconds
 * @param type
 *   the event type, such as `LOGIN` or `LOGIN_ERROR`
 * @param error
 *   the error of a failed action, such as `invalid_user_credentials`
 */
case class Event(
  id:        Option[String]      = None,
  time:      Long,
  `type`:    EventType,
  realmId:   Option[String]      = None,
  clientId:  Option[String]      = None,
  userId:    Option[UserId]      = None,
  sessionId: Option[String]      = None,
  ipAddress: Option[String]      = None,
  error:     Option[String]      = None,
  details:   Map[String, String] = Map.empty
) derives DecoderObject
