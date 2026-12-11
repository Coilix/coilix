package dev.coilix.keycloak.admin

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Ref
import cats.effect.std.Mutex
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.KeycloakMetrics
import io.circe.HCursor
import io.circe.jawn
import org.http4s.Method
import org.http4s.Request
import org.http4s.Uri
import org.http4s.UrlForm
import org.http4s.client.Client
import scala.concurrent.duration.DurationLong
import scala.concurrent.duration.FiniteDuration

/**
 * The default [[dev.coilix.keycloak.admin.AdminTokens]]: keeps one access token in `state` and replaces it `margin` before it
 * expires, with its refresh token while that is valid and with a new sign-in otherwise. `mutex` lets one call renew the token
 * while the others wait for it. Neither the form nor the answer of the token endpoint reaches an error or a log.
 *
 * @param client
 *   the name of the Admin API client, for errors
 * @param endpoint
 *   the token endpoint of the realm the client signs in to
 * @param grant
 *   how the client signs in
 * @param margin
 *   how long before its expiry a token is replaced
 * @param http
 *   sends the requests
 * @param state
 *   the kept token
 * @param mutex
 *   lets one call renew the token at a time
 * @param metrics
 *   records the durations of the requests to the token endpoint
 */
@Slf4s
case class RefreshingAdminTokens(
  client:   String,
  endpoint: Uri,
  grant:    AdminGrant,
  margin:   FiniteDuration,
  http:     Client[IO],
  state:    Ref[IO, Option[AdminToken]],
  mutex:    Mutex[IO],
  metrics:  KeycloakMetrics = KeycloakMetrics.none
) extends AdminTokens {

  private val operation: AdminOperation = AdminOperation(AdminMethod.Post, "/realms/{realm}/protocol/openid-connect/token")

  override def current: EitherIO[KeycloakError, String] =
    EitherT(usable.flatMap {
      case Some(token) => IO.pure(Right(token.access))
      case None        => mutex.lock.surround(renewed.value)
    })

  override def reject(access: String): IO[Unit] =
    state.update(_.map(token => if (token.access == access) token.copy(replaceAt = 0.nanos) else token))

  private def usable: IO[Option[AdminToken]] =
    (IO.monotonic, state.get).mapN((now, kept) => kept.filter(_.usableAt(now)))

  private def renewed: EitherIO[KeycloakError, String] =
    EitherT.liftF(usable).flatMap {
      case Some(token) => EitherT.rightT(token.access)
      case None        => obtained.semiflatTap(token => state.set(Some(token))).map(_.access)
    }

  private def obtained: EitherIO[KeycloakError, AdminToken] =
    EitherT.liftF((IO.monotonic, state.get).tupled).flatMap { (now, kept) =>
      kept.flatMap(_.refreshableAt(now)) match {
        case Some(refresh) => requested(grant.refreshForm(refresh)).recoverWith { case _: KeycloakError.SignInRefused => signedIn }
        case None          => signedIn
      }
    }

  private def signedIn: EitherIO[KeycloakError, AdminToken] =
    EitherT.liftF(logF.debug(s"Signing in Keycloak admin client $client")).flatMap(_ => requested(grant.tokenForm))

  private def requested(form: List[(String, String)]): EitherIO[KeycloakError, AdminToken] =
    EitherT(
      metrics.timed(client, operation.toString)(
        http
          .run(Request[IO](Method.POST, endpoint).withEntity(UrlForm(form*)))
          .use(response => response.bodyText.compile.string.map(response.status.code -> _))
      )(_._1)
        .attempt
    ).leftMap(failure => KeycloakError.Unreachable(operation, RefreshingAdminTokens.reason(failure))).flatMap { (status, body) =>
      if (status >= 200 && status < 300) EitherT(answered(body))
      else EitherT.leftT(KeycloakError.SignInRefused(client, status, KeycloakProblem.of(body)))
    }

  private def answered(body: String): IO[Either[KeycloakError, AdminToken]] =
    IO.monotonic.map { now =>
      jawn.parse(body).toOption.map(_.hcursor).flatMap(tokenOf(_, now)).toRight(
        KeycloakError.Unreadable(operation, "the answer of the token endpoint has no access_token and expires_in")
      )
    }

  private def tokenOf(answer: HCursor, now: FiniteDuration): Option[AdminToken] =
    for {
      access    <- answer.get[String]("access_token").toOption
      expiresIn <- answer.get[Long]("expires_in").toOption
    } yield AdminToken(
      access       = access,
      replaceAt    = now + expiresIn.seconds - margin,
      refresh      = answer.get[String]("refresh_token").toOption,
      refreshUntil = now + answer.get[Long]("refresh_expires_in").toOption.getOrElse(0L).seconds - margin
    )
}

/** Creates [[dev.coilix.keycloak.admin.RefreshingAdminTokens]]. */
object RefreshingAdminTokens {

  /** Tokens of the client `name` signing in to `base` with `settings`, without a token yet, timed in `metrics`. */
  def of(
    name:     String,
    base:     Uri,
    settings: AdminClientSettings,
    grant:    AdminGrant,
    http:     Client[IO],
    metrics:  KeycloakMetrics = KeycloakMetrics.none
  ): IO[RefreshingAdminTokens] =
    (Ref.of[IO, Option[AdminToken]](None), Mutex[IO]).mapN { (state, mutex) =>
      RefreshingAdminTokens(name, endpointOf(base, settings.realm), grant, settings.tokenRefreshMargin, http, state, mutex, metrics)
    }

  /** The token endpoint of `realm` at `base`. */
  def endpointOf(base: Uri, realm: String): Uri = base / "realms" / realm / "protocol" / "openid-connect" / "token"

  /** The kind and message of a failure to reach Keycloak. */
  def reason(failure: Throwable): String =
    s"${failure.getClass.getSimpleName}: ${Option(failure.getMessage).getOrElse("no message")}"
}
