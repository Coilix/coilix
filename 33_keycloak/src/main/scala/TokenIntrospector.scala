package dev.coilix.keycloak

import cats.data.EitherT
import com.nimbusds.jwt.JWTClaimsSet
import dev.coilix.common.EitherIO
import dev.coilix.security.AuthenticationError

/**
 * Asks Keycloak for the claims of a token it issued, which a lightweight access token leaves out. The module's bean is
 * [[dev.coilix.keycloak.HttpTokenIntrospector]]; a bean of this type replaces it, for example in tests.
 */
trait TokenIntrospector {

  /**
   * The claims Keycloak keeps for `token` at `endpoint`; `InvalidCredentials` when the token is not active, `Unavailable` when
   * Keycloak cannot be asked or refuses the client.
   */
  def introspect(endpoint: RealmIntrospection, token: String): EitherIO[AuthenticationError, JWTClaimsSet]
}

/** Introspectors that do not ask Keycloak. */
object TokenIntrospector {

  /** Refuses every token as `Unavailable`, for verifiers whose realms have no introspection. */
  val unavailable: TokenIntrospector = (_: RealmIntrospection, _: String) =>
    EitherT.leftT(AuthenticationError.Unavailable("no token introspection is configured"))
}
