package dev.coilix.web

import cats.effect.IO
import dev.coilix.diagnostics.Health
import dev.coilix.diagnostics.HealthStatus
import java.nio.charset.StandardCharsets

/**
 * The endpoints of the management server: `GET /health/liveness` and `GET /health/readiness` with the status of the
 * [[dev.coilix.diagnostics.Health]] of the application, `200` when it is up or degraded and `503` when it is down.
 *
 * @param health
 *   the health of the application, none when diagnostics are switched off
 */
case class ManagementRoutes(health: Option[Health]) {

  /** The response to a request to the management server. */
  def handle(request: HttpRequest): IO[HttpResponse] =
    (request.method, request.path) match {
      case (HttpMethod.Get, "/health/liveness")  => answered(_.liveness)
      case (HttpMethod.Get, "/health/readiness") => answered(_.readiness)
      case _                                     => IO.pure(HttpResponse(Status.NotFound))
    }

  private def answered(status: Health => IO[HealthStatus]): IO[HttpResponse] =
    health.fold(IO.pure(HealthStatus.Up))(current => current.refresh() *> status(current)).map(responseOf)

  private def responseOf(status: HealthStatus): HttpResponse =
    HttpResponse.bytes(
      if (status == HealthStatus.Down) Status.ServiceUnavailable else Status.Ok,
      "application/json",
      s"""{"status":"${status.toString.toUpperCase}"}""".getBytes(StandardCharsets.UTF_8)
    )
}
