package dev.coilix.demo
package workshop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Authenticator
import dev.coilix.security.Credentials
import dev.coilix.security.Principal

/**
 * Authenticates the staff by the bearer token printed on their badges, standing in for an identity provider such as
 * Keycloak.
 *
 * @param badges
 *   the staff by the token of their badge
 */
case class StaffBadges(badges: Map[String, Principal]) extends Authenticator {

  override def authenticate(credentials: Credentials): EitherT[IO, AuthenticationError, Principal] =
    credentials match {
      case Credentials.Bearer(token) =>
        EitherT.fromOption[IO](badges.get(token), AuthenticationError.InvalidCredentials("unknown badge"))
    }
}
