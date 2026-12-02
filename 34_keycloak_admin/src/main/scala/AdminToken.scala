package dev.coilix.keycloak.admin

import scala.concurrent.duration.FiniteDuration

/**
 * An access token of an Admin API client with the monotonic times of cats-effect at which it and its refresh token stop being
 * used. `toString` never shows a token.
 *
 * @param access
 *   the access token
 * @param replaceAt
 *   when the access token is replaced, `tokenRefreshMargin` before it expires
 * @param refresh
 *   the refresh token, if Keycloak issued one
 * @param refreshUntil
 *   when the refresh token stops being used
 */
case class AdminToken(access: String, replaceAt: FiniteDuration, refresh: Option[String], refreshUntil: FiniteDuration) {

  /** Whether the access token can still be sent at `now`. */
  def usableAt(now: FiniteDuration): Boolean = now < replaceAt

  /** The refresh token, if it can still be exchanged at `now`. */
  def refreshableAt(now: FiniteDuration): Option[String] = refresh.filter(_ => now < refreshUntil)

  override def toString: String = s"AdminToken(replaceAt = $replaceAt, refresh = ${refresh.isDefined})"
}
