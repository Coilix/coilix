package dev.coilix.security

import cats.data.EitherT
import cats.effect.IO

/** The [[dev.coilix.security.Authenticator]] of an application without an identity module: it refuses every credentials. */
case class NoAuthenticator() extends Authenticator {

  override def authenticate(credentials: Credentials): EitherT[IO, AuthenticationError, Principal] =
    EitherT.leftT(AuthenticationError.InvalidCredentials("no identity module checks credentials in this application"))
}
