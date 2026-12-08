package dev.coilix.keycloak

import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.metrics.MetricCounter
import dev.coilix.metrics.MetricHistogram
import dev.coilix.metrics.Metrics
import dev.coilix.metrics.OpenTelemetryMetrics
import io.opentelemetry.api.OpenTelemetry
import org.http4s.Uri
import org.http4s.client.Client

/**
 * The metrics of the calls to Keycloak:
 *
 *   - `coilix_keycloak_tokens_total` (`realm`, `result` `valid`, `invalid` or `unavailable`), the tokens checked by the
 *     verifier; tokens answered from the `keycloak-tokens` cache are not checked again, and a token of no allowed realm has
 *     the realm `unknown`,
 *   - `coilix_keycloak_requests_duration_seconds` (`client`, `operation`, `status`), the durations of the HTTP requests: the
 *     key sets (`jwks`) and the introspection (`introspection`) with the realm as `client`, and the token and Admin API calls
 *     of an admin client with its name as `client` and the method and path template as `operation`; `status` is the HTTP
 *     status or `error` when Keycloak could not be reached.
 *
 * @param tokens
 *   the counter of checked tokens
 * @param requests
 *   the histogram of request durations
 */
case class KeycloakMetrics(tokens: MetricCounter, requests: MetricHistogram) {

  /** Counts a token of `realm` checked with `result`. */
  def checked(realm: String, result: String): IO[Unit] =
    tokens.increment("realm" -> realm, "result" -> result)

  /** Runs the request `effect` of `client` and records its duration with the status that `status` reads from its answer. */
  def timed[A](client: String, operation: String)(effect: IO[A])(status: A => Int): IO[A] =
    IO.monotonic.flatMap(start =>
      effect.attempt.flatTap(answer =>
        IO.monotonic.flatMap(end =>
          requests.recordDuration(
            end - start,
            "client"    -> client,
            "operation" -> operation,
            "status"    -> answer.fold(_ => KeycloakMetrics.Error, status(_).toString)
          )
        )
      ).rethrow
    )

  /**
   * `client` recording each request as `operation`, with the realm of its path as the client, until the headers of the answer
   * arrive.
   */
  def measured(client: Client[IO], operation: String): Client[IO] =
    Client(request =>
      Resource.eval(IO.monotonic).flatMap(start =>
        client.run(request).attempt.evalTap(answer =>
          IO.monotonic.flatMap(end =>
            requests.recordDuration(
              end - start,
              "client"    -> KeycloakMetrics.realmOf(request.uri),
              "operation" -> operation,
              "status"    -> answer.fold(_ => KeycloakMetrics.Error, _.status.code.toString)
            )
          )
        ).rethrow
      )
    )
}

/** The names of the metrics and the instruments on a [[dev.coilix.metrics.Metrics]]. */
object KeycloakMetrics {

  /** The name of the counter of checked tokens. */
  val tokensName: String = "coilix_keycloak_tokens_total"

  /** The name of the histogram of request durations. */
  val requestsName: String = "coilix_keycloak_requests_duration_seconds"

  /** The status of a request that got no answer. */
  val Error: String = "error"

  /** The realm of a token that no allowed realm issued. */
  val UnknownRealm: String = "unknown"

  /** The operation of reading a key set. */
  val Jwks: String = "jwks"

  /** The operation of introspecting a token. */
  val Introspection: String = "introspection"

  /** The instruments on `metrics`. */
  def apply(metrics: Metrics): KeycloakMetrics =
    KeycloakMetrics(
      metrics.counter(tokensName, "Tokens checked by the Keycloak verifier, by realm and result"),
      metrics.histogram(requestsName, "Durations of the HTTP requests to Keycloak", "s")
    )

  /** Instruments that record nothing. */
  val none: KeycloakMetrics =
    KeycloakMetrics(OpenTelemetryMetrics(OpenTelemetry.noop().getMeter(OpenTelemetryMetrics.meterName)))

  private val realmPath = """.*/realms/([^/]+)(/.*)?""".r

  private def realmOf(uri: Uri): String =
    uri.path.renderString match {
      case realmPath(realm, _) => Uri.decode(realm)
      case _                   => UnknownRealm
    }
}
