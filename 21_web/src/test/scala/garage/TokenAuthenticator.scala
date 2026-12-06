package dev.coilix.web
package garage

import cats.data.EitherT
import dev.coilix.annotation.Component
import dev.coilix.common.EitherIO
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Authenticator
import dev.coilix.security.BearerToken
import dev.coilix.security.Credentials
import dev.coilix.security.Principal

/**
 * Accepts the tokens `mechanic` and `foreman` as users with those roles and the key of bay 1 as a mechanic; `offline` stands
 * for an identity provider that is down.
 */
@Component
final class TokenAuthenticator extends Authenticator {
  override def authenticate(credentials: Credentials): EitherIO[AuthenticationError, Principal] =
    credentials match {
      case BearerToken(role @ ("mechanic" | "foreman")) =>
        EitherT.rightT(Principal(s"$role-1", role, roles = Set(role)))
      case GarageKey("bay-1")                           => EitherT.rightT(Principal("bay-1", "bay 1", roles = Set("mechanic")))
      case BearerToken("offline")                       => EitherT.leftT(AuthenticationError.Unavailable("the identity provider is down"))
      case _                                            => EitherT.leftT(AuthenticationError.InvalidCredentials("unknown token"))
    }
}
