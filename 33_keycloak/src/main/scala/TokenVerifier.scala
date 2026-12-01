package dev.coilix.keycloak

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.security.AuthenticationError

/** Checks an access token locally, without asking Keycloak about it. A bean of this type replaces the module's verifier. */
trait TokenVerifier {

  /**
   * The verified `token`: `InvalidCredentials` when it is malformed, from a realm that is not allowed, badly signed, expired or
   * for another audience, and `Unavailable` when the keys of its realm cannot be read.
   */
  def verify(token: String): EitherT[IO, AuthenticationError, VerifiedToken]
}
