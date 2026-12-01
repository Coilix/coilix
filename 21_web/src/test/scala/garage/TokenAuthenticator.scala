package dev.coilix.web
package garage

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Authenticator
import dev.coilix.security.Credentials
import dev.coilix.security.Principal

/** Accepts the tokens `mechanic` and `foreman` as users with those roles; `offline` stands for an identity provider that is down. */
@Component
final class TokenAuthenticator extends Authenticator {
  override def authenticate(credentials: Credentials): EitherT[IO, AuthenticationError, Principal] =
    credentials match {
      case Credentials.Bearer(role @ ("mechanic" | "foreman")) =>
        EitherT.rightT(Principal(s"$role-1", role, realmRoles = Set(role)))
      case Credentials.Bearer("offline")                       => EitherT.leftT(AuthenticationError.Unavailable("the identity provider is down"))
      case _                                                   => EitherT.leftT(AuthenticationError.InvalidCredentials("unknown token"))
    }
}
