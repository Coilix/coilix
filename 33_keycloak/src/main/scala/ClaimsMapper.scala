package dev.coilix.keycloak

import dev.coilix.security.AuthenticationError
import dev.coilix.security.Principal

/**
 * Turns the claims of a verified token into the [[dev.coilix.security.Principal]] of the request. A bean of this type replaces
 * [[dev.coilix.keycloak.KeycloakClaimsMapper]], for example to read claims of the application's own protocol mappers.
 */
trait ClaimsMapper {

  /** The principal of `token`, or `InvalidCredentials` when a claim it needs is missing. */
  def principal(token: VerifiedToken): Either[AuthenticationError, Principal]
}
