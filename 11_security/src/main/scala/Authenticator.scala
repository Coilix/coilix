package dev.coilix.security

import cats.data.EitherT
import cats.effect.IO

/**
 * Finds out who presents the credentials of a request. The modules that serve requests, such as `web`, call it, and an
 * identity module, such as `keycloak`, provides it as a bean. Without one, [[dev.coilix.security.NoAuthenticator]] refuses
 * every credentials, so only public operations can be called.
 */
trait Authenticator {

  /** The principal of the credentials, or why there is none. */
  def authenticate(credentials: Credentials): EitherT[IO, AuthenticationError, Principal]
}
