package dev.coilix.web

import cats.effect.IO
import dev.coilix.diagnostics.Health
import dev.coilix.diagnostics.HealthStatus
import dev.coilix.metrics.MetricsExposition
import java.nio.charset.StandardCharsets

/**
 * The endpoints of the management server: `GET /health/liveness` and `GET /health/readiness` with the status of the
 * [[dev.coilix.diagnostics.Health]] of the application, `200` when it is up or degraded and `503` when it is down, and
 * `GET /metrics` with the text of the [[dev.coilix.metrics.MetricsExposition]], `404` without one.
 *
 * @param health
 *   the health of the application, none when diagnostics are switched off
 * @param metrics
 *   the metrics for a monitoring system, none when no module provides them
 */
case class ManagementRoutes(health: Option[Health], metrics: Option[MetricsExposition] = None) {

  /** The response to a request to the management server. */
  def handle(request: HttpRequest): IO[HttpResponse] =
    (request.method, request.path) match {
      case (HttpMethod.Get, "/health/liveness")  => answered(_.liveness)
      case (HttpMethod.Get, "/health/readiness") => answered(_.readiness)
      case (HttpMethod.Get, "/metrics")          => metrics.fold(IO.pure(HttpResponse(Status.NotFound)))(exposed)
      case _                                     => IO.pure(HttpResponse(Status.NotFound))
    }

  private def exposed(exposition: MetricsExposition): IO[HttpResponse] =
    exposition.render.map(text => HttpResponse.bytes(Status.Ok, exposition.contentType, text.getBytes(StandardCharsets.UTF_8)))

  private def answered(status: Health => IO[HealthStatus]): IO[HttpResponse] =
    health.fold(IO.pure(HealthStatus.Up))(current => current.refresh() *> status(current)).map(responseOf)

  private def responseOf(status: HealthStatus): HttpResponse =
    HttpResponse.bytes(
      if (status == HealthStatus.Down) Status.ServiceUnavailable else Status.Ok,
      "application/json",
      s"""{"status":"${status.toString.toUpperCase}"}""".getBytes(StandardCharsets.UTF_8)
    )
}
