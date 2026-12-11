package dev.coilix.keycloak.admin

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.KeycloakMetrics
import fs2.Chunk
import fs2.Stream
import io.circe.Printer
import org.http4s.AuthScheme
import org.http4s.Credentials
import org.http4s.Headers
import org.http4s.MediaRange
import org.http4s.MediaType
import org.http4s.Method
import org.http4s.QValue
import org.http4s.Query
import org.http4s.Request
import org.http4s.Response
import org.http4s.Uri
import org.http4s.UrlForm
import org.http4s.client.Client
import org.http4s.headers.Accept
import org.http4s.headers.Authorization
import org.http4s.headers.Location
import org.http4s.headers.`Content-Type`
import org.http4s.multipart.Multiparts
import org.http4s.multipart.Part
import scodec.bits.ByteVector

/**
 * The default [[dev.coilix.keycloak.admin.KeycloakAdminClient]] on an http4s client: builds the address from the segments of
 * the path, sends the request with a token of `tokens`, sends it once more with a new token after `401`, and turns any other
 * status that is not a success into the matching [[dev.coilix.keycloak.admin.KeycloakError]]. Logs name the operation, not
 * the path.
 *
 * @param name
 *   the name of the client
 * @param base
 *   the address of Keycloak
 * @param http
 *   sends the requests
 * @param tokens
 *   the access tokens of the client
 * @param metrics
 *   records the durations of the requests
 */
@Slf4s
case class HttpKeycloakAdminClient(
  name:    String,
  base:    Uri,
  http:    Client[IO],
  tokens:  AdminTokens,
  metrics: KeycloakMetrics = KeycloakMetrics.none
) extends KeycloakAdminClient {

  override def send[A](request: AdminRequest[A]): EitherIO[KeycloakError, A] =
    for {
      uri    <- EitherT.fromEither[IO](addressOf(request))
      answer <- authorized(request, uri)
      result <- EitherT.fromEither[IO](readOf(request, answer))
    } yield result

  private def addressOf(request: AdminRequest[?]): Either[KeycloakError, Uri] =
    request.path.unsendable match {
      case Some((parameter, value)) =>
        Left(KeycloakError.Rejected(request.operation, s"the value '$value' of $parameter cannot be sent as one path segment"))
      case None                     =>
        Right(request.path.segments.foldLeft(base)((uri, segment) => uri / segment.text).copy(query =
          Query.fromPairs(request.query*)
        ))
    }

  private def authorized(request: AdminRequest[?], uri: Uri): EitherIO[KeycloakError, AdminReply] =
    tokens.current.flatMap(token => exchanged(request, uri, token).map(token -> _)).flatMap {
      case (token, answer) if answer.status == 401 =>
        EitherT.liftF(tokens.reject(token) *>
          logF.info(s"Keycloak refused the token of client $name for ${request.operation}, signing in again"))
          .flatMap(_ => tokens.current.flatMap(exchanged(request, uri, _)))
      case (_, answer)                             => EitherT.rightT(answer)
    }

  private def exchanged(request: AdminRequest[?], uri: Uri, token: String): EitherIO[KeycloakError, AdminReply] =
    EitherT(
      metrics.timed(name, request.operation.toString)(
        httpRequest(request, uri, token)
          .flatMap(http.run)
          .use(response => response.body.compile.to(ByteVector).map(AdminReply(response.status.code, location(response), _)))
      )(_.status)
        .timed
        .flatTap((took, answer) => logF.debug(s"${request.operation} answered ${answer.status} in ${took.toMillis} ms"))
        .map(_._2)
        .attempt
    ).leftMap(failure => KeycloakError.Unreachable(request.operation, RefreshingAdminTokens.reason(failure)))

  private def httpRequest(request: AdminRequest[?], uri: Uri, token: String): Resource[IO, Request[IO]] = {
    val sent =
      Request[IO](
        methodOf(request.method),
        uri,
        headers = Headers(Authorization(Credentials.Token(AuthScheme.Bearer, token)), HttpKeycloakAdminClient.accepted)
      )
    request.body match {
      case Some(AdminBody.Document(json))           =>
        Resource.pure(sent.withEntity(HttpKeycloakAdminClient.printer.print(json)).withContentType(`Content-Type`(
          MediaType.application.json
        )))
      case Some(AdminBody.Text(text))               =>
        Resource.pure(sent.withEntity(text).withContentType(`Content-Type`(MediaType.text.plain)))
      case Some(AdminBody.Form(fields))             => Resource.pure(sent.withEntity(UrlForm(fields*)))
      case Some(AdminBody.Multipart(fields, files)) => Resource.eval(multipart(sent, fields, files))
      case None                                     => Resource.pure(sent)
    }
  }

  private def multipart(sent: Request[IO], fields: List[(String, String)], files: List[AdminFile]): IO[Request[IO]] = {
    val parts = fields.map((name, value) => Part.formData[IO](name, value)) ++ files.map(filePart)
    Multiparts.forSync[IO].flatMap(_.multipart(parts.toVector)).map(body =>
      sent.withEntity(body).withHeaders(sent.headers ++
        body.headers)
    )
  }

  private def filePart(file: AdminFile): Part[IO] =
    Part.fileData[IO](file.field, file.name, Stream.chunk(Chunk.byteVector(file.content)))

  private def readOf[A](request: AdminRequest[A], answer: AdminReply): Either[KeycloakError, A] =
    if (answer.status >= 200 && answer.status < 300) request.read(request.operation, answer)
    else Left(HttpKeycloakAdminClient.failure(request.operation, answer.status, KeycloakProblem.of(answer.body)))

  private def location(response: Response[IO]): Option[String] = response.headers.get[Location].map(_.uri.renderString)

  private def methodOf(method: AdminMethod): Method =
    method match {
      case AdminMethod.Get    => Method.GET
      case AdminMethod.Post   => Method.POST
      case AdminMethod.Put    => Method.PUT
      case AdminMethod.Delete => Method.DELETE
    }
}

/** The mapping of statuses to errors. */
object HttpKeycloakAdminClient {

  private val printer: Printer = Printer.noSpaces.copy(dropNullValues = true)

  private val accepted: Accept =
    Accept(MediaType.application.json.withQValue(QValue.One), MediaRange.`*/*`.withQValue(QValue.unsafeFromString("0.5")))

  /** The error of a status that is not a success. */
  def failure(operation: AdminOperation, status: Int, problem: KeycloakProblem): KeycloakError =
    status match {
      case 400           => KeycloakError.Invalid(operation, problem)
      case 401           => KeycloakError.Unauthorized(operation, problem)
      case 403           => KeycloakError.Forbidden(operation, problem)
      case 404           => KeycloakError.NotFound(operation, problem)
      case 409           => KeycloakError.Conflict(operation, problem)
      case s if s >= 500 => KeycloakError.ServerFailure(operation, s, problem)
      case s             => KeycloakError.UnexpectedStatus(operation, s, problem)
    }
}
