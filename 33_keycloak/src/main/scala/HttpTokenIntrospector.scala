package dev.coilix.keycloak

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import com.nimbusds.jwt.JWTClaimsSet
import dev.coilix.common.EitherIO
import dev.coilix.security.AuthenticationError
import org.http4s.BasicCredentials
import org.http4s.Headers
import org.http4s.MediaType
import org.http4s.Method
import org.http4s.Request
import org.http4s.Status
import org.http4s.Uri
import org.http4s.UrlForm
import org.http4s.client.Client
import org.http4s.headers.Accept
import org.http4s.headers.Authorization

/**
 * The default [[dev.coilix.keycloak.TokenIntrospector]]: posts the token to the introspection endpoint of the realm with the
 * client credentials in Basic authentication (RFC 7662) and reads the JSON answer.
 *
 * @param client
 *   sends the requests
 */
case class HttpTokenIntrospector(client: Client[IO]) extends TokenIntrospector {

  override def introspect(endpoint: RealmIntrospection, token: String): EitherIO[AuthenticationError, JWTClaimsSet] =
    for {
      uri    <- EitherT.fromEither[IO](Uri.fromString(endpoint.uri).leftMap(_ => unavailable(s"${endpoint.uri} is not an address")))
      answer <- EitherT(client.run(request(endpoint, uri, token)).use(response =>
                  response.bodyText.compile.string.map(response.status -> _)
                ).attempt).leftMap(failure => unavailable(s"the introspection endpoint cannot be reached: ${failure.getMessage}"))
      claims <- EitherT.fromEither[IO](claimsOf(answer._1, answer._2))
    } yield claims

  private def request(endpoint: RealmIntrospection, uri: Uri, token: String): Request[IO] =
    Request[IO](
      Method.POST,
      uri,
      headers = Headers(
        Authorization(BasicCredentials(endpoint.clientId, endpoint.clientSecret.value)),
        Accept(MediaType.application.json)
      )
    ).withEntity(UrlForm("token" -> token, "token_type_hint" -> "access_token"))

  private def claimsOf(status: Status, body: String): Either[AuthenticationError, JWTClaimsSet] =
    if (status != Status.Ok) Left(unavailable(s"the introspection endpoint answered ${status.code}"))
    else
      Either
        .catchNonFatal(JWTClaimsSet.parse(body))
        .leftMap(_ => unavailable("the introspection endpoint did not answer with JSON"))
        .flatMap(active)

  private def active(claims: JWTClaimsSet): Either[AuthenticationError, JWTClaimsSet] =
    Either.cond(
      Either.catchNonFatal(Option(claims.getBooleanClaim("active"))).toOption.flatten.exists(_.booleanValue),
      claims,
      AuthenticationError.InvalidCredentials("the token is not active")
    )

  private def unavailable(reason: String): AuthenticationError = AuthenticationError.Unavailable(reason)
}
