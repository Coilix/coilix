package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/**
 * A token for client registration to create (`ClientInitialAccessCreatePresentation`).
 *
 * @param expiration
 *   how long it is valid, in seconds; `0` for no limit
 * @param count
 *   how many clients it may register
 */
case class NewInitialAccessToken(expiration: Int, count: Int, webOrigins: List[String] = Nil) derives EncoderObject
