package dev.coilix.keycloak

import dev.coilix.security.Principal
import scala.concurrent.duration.FiniteDuration

/**
 * The principal of a verified token as kept in the cache `keycloak-tokens`.
 *
 * @param principal
 *   the principal of the token
 * @param timeToLive
 *   how long it is kept: until the token expires
 */
case class AuthenticatedToken(principal: Principal, timeToLive: FiniteDuration)
