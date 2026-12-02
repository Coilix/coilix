package dev.coilix.keycloak.admin

import cats.effect.IO
import cats.effect.Ref
import cats.syntax.all.*
import dev.coilix.config.valuetype.Secret
import org.http4s.Header
import org.http4s.HttpApp
import org.http4s.Request
import org.http4s.Response
import org.http4s.Status
import org.http4s.Uri
import org.http4s.client.Client
import org.http4s.headers.Accept
import org.http4s.headers.Authorization
import org.http4s.headers.Location
import org.http4s.headers.`Content-Type`

final case class Recorded(
  method:      String,
  path:        String,
  query:       String,
  body:        String,
  token:       Option[String],
  contentType: Option[String] = None,
  accept:      Option[String] = None
)

final case class FakeKeycloak(recorded: Ref[IO, List[Recorded]], issued: Ref[IO, Int], answer: Recorded => IO[Response[IO]]) {

  def http: Client[IO] = Client.fromHttpApp(HttpApp[IO](handle))

  def requests: IO[List[Recorded]] = recorded.get.map(_.reverse)

  def adminRequests: IO[List[Recorded]] = requests.map(_.filterNot(_.path.endsWith("/token")))

  def admin: IO[KeycloakAdminClient] = adminWith(AdminClientSettings(FakeKeycloak.base, clientSecret = Some(Secret("s3cret"))))

  def adminWith(settings: AdminClientSettings): IO[KeycloakAdminClient] = {
    val base = Uri.unsafeFromString(settings.url)
    IO.fromEither(settings.grant.leftMap(IllegalArgumentException(_)))
      .flatMap(grant => RefreshingAdminTokens.of("main", base, settings, grant, http))
      .map(HttpKeycloakAdminClient("main", base, http, _))
  }

  private def handle(request: Request[IO]): IO[Response[IO]] =
    request.bodyText.compile.string.flatMap { body =>
      val call = Recorded(
        request.method.name,
        request.uri.path.renderString,
        request.uri.query.renderString,
        body,
        request.headers.get[Authorization].map(_.credentials.renderString.stripPrefix("Bearer ")),
        request.headers.get[`Content-Type`].map(header => s"${header.mediaType.mainType}/${header.mediaType.subType}"),
        request.headers.get[Accept].map(Header[Accept].value)
      )
      recorded.update(call :: _) *> answer(call)
    }
}

object FakeKeycloak {

  val base: String = "http://keycloak.test"

  def of(answer: PartialFunction[Recorded, IO[Response[IO]]]): IO[FakeKeycloak] = withTokens(PartialFunction.empty, answer)

  def withTokens(
    tokens: PartialFunction[Recorded, IO[Response[IO]]],
    answer: PartialFunction[Recorded, IO[Response[IO]]] = PartialFunction.empty
  ): IO[FakeKeycloak] =
    (Ref.of[IO, List[Recorded]](Nil), Ref.of[IO, Int](0)).flatMapN { (recorded, issued) =>
      IO.pure(FakeKeycloak(recorded, issued, call => answered(issued, tokens, answer, call)))
    }

  def json(status: Status, body: String): IO[Response[IO]] =
    IO.pure(Response[IO](status).withEntity(body))

  def created(location: String): IO[Response[IO]] =
    IO.pure(Response[IO](Status.Created).putHeaders(Location(Uri.unsafeFromString(location))))

  val noContent: IO[Response[IO]] = IO.pure(Response[IO](Status.NoContent))

  def token(number: Int, expiresIn: Int = 300, refresh: Boolean = false): String = {
    val refreshed = if (refresh) s""","refresh_token":"refresh-$number","refresh_expires_in":1800""" else ""
    s"""{"access_token":"token-$number","expires_in":$expiresIn,"token_type":"Bearer"$refreshed}"""
  }

  private def answered(
    issued: Ref[IO, Int],
    tokens: PartialFunction[Recorded, IO[Response[IO]]],
    answer: PartialFunction[Recorded, IO[Response[IO]]],
    call:   Recorded
  ): IO[Response[IO]] =
    if (call.path.endsWith("/protocol/openid-connect/token"))
      tokens.applyOrElse(call, _    => issued.updateAndGet(_ + 1).flatMap(number => json(Status.Ok, token(number))))
    else answer.applyOrElse(call, _ => json(Status.NotFound, """{"error":"HTTP 404 Not Found"}"""))
}
