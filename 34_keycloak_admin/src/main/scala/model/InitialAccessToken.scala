package dev.coilix.keycloak.admin
package model

import dev.coilix.config.valuetype.Secret
import dev.coilix.json.DecoderObject

/**
 * A token that lets clients register themselves (`ClientInitialAccessPresentation`).
 *
 * @param token
 *   the token, only in the answer that creates it
 * @param timestamp
 *   when it was created, in epoch seconds
 * @param expiration
 *   how long it is valid, in seconds
 * @param count
 *   how many clients it may register
 */
case class InitialAccessToken(
  id:             String,
  token:          Option[Secret] = None,
  timestamp:      Option[Int]    = None,
  expiration:     Option[Int]    = None,
  count:          Option[Int]    = None,
  remainingCount: Option[Int]    = None
) derives DecoderObject
