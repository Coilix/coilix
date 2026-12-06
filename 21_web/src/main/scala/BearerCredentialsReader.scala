package dev.coilix.web

import dev.coilix.security.AuthenticationError
import dev.coilix.security.BearerToken
import dev.coilix.security.Credentials

/**
 * The default [[dev.coilix.web.CredentialsReader]]: a [[dev.coilix.security.BearerToken]] from the `Authorization: Bearer`
 * header, nothing without the header, and `InvalidCredentials` for another scheme or an empty token.
 */
case class BearerCredentialsReader() extends CredentialsReader {

  override def read(request: HttpRequest): Either[AuthenticationError, Option[Credentials]] =
    request.header("authorization").map(_.trim) match {
      case None                                                   => Right(None)
      case Some(value) if value.toLowerCase.startsWith("bearer ") =>
        val token = value.drop("bearer ".length).trim
        Either.cond(token.nonEmpty, Some(BearerToken(token)), AuthenticationError.InvalidCredentials("the bearer token is empty"))
      case Some(_)                                                => Left(AuthenticationError.InvalidCredentials("only bearer tokens are accepted"))
    }
}
