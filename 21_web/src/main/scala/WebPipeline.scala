package dev.coilix.web

import cats.effect.IO
import dev.coilix.annotation.Slf4s
import dev.coilix.metrics.MetricHistogram
import dev.coilix.metrics.Metrics
import java.util.UUID
import org.slf4j.MDC
import scala.concurrent.duration.FiniteDuration

/**
 * The way of every request to the endpoints: its identifier in the MDC and in the response, CORS, the
 * [[dev.coilix.web.HttpFilter]] beans in order, the [[dev.coilix.web.WebRouter]], the access log and the duration of the
 * request in the histogram `http_server_request_duration_seconds` with the tags `method`, `route` (the path template, or
 * `<unmatched>`) and `status`.
 *
 * @param settings
 *   the web settings
 * @param filters
 *   the filters, in order
 * @param router
 *   the router of the endpoints
 * @param durations
 *   the histogram of the durations of requests
 */
@Slf4s
case class WebPipeline(settings: WebSettings, filters: List[HttpFilter], router: WebRouter, durations: MetricHistogram) {

  /** The response to the request. */
  def handle(request: HttpRequest): IO[HttpResponse] =
    requestIdOf(request).flatMap { requestId =>
      (IO(MDC.put("requestId", requestId)) *> answered(request, requestId).timed.flatMap((took, response) =>
        (logged(request, response, took.toMillis) *> measured(request, response, took)).as(response.withHeader(
          "X-Request-Id",
          requestId
        ))
      )).guarantee(IO(MDC.remove("requestId")))
    }

  private def answered(request: HttpRequest, requestId: String): IO[HttpResponse] =
    if (isPreflight(request)) IO.pure(preflight(request))
    else filtered(request, requestId).map(withCors(request, _))

  private def filtered(request: HttpRequest, requestId: String): IO[HttpResponse] = {
    val last: HttpRequest => IO[HttpResponse] = router.handle(_, requestId)
    filters.foldRight(last)((filter, next) =>
      (current: HttpRequest) => if (filter.appliesTo(current)) filter.filter(current, next) else next(current)
    )(
      request
    )
  }

  private def requestIdOf(request: HttpRequest): IO[String] =
    traceIdOf(request).orElse(request.header("x-request-id").filter(_.nonEmpty)).fold(IO(UUID.randomUUID().toString))(IO.pure)

  private def traceIdOf(request: HttpRequest): Option[String] =
    request.header("traceparent").map(_.split('-').toList).collect { case _ :: traceId :: _ if traceId.nonEmpty => traceId }

  private def isPreflight(request: HttpRequest): Boolean =
    request.method == HttpMethod.Options && request.header("origin").isDefined &&
      request.header("access-control-request-method").isDefined

  private def preflight(request: HttpRequest): HttpResponse =
    withCors(
      request,
      HttpResponse(Status.NoContent).withHeaders(
        Map(
          "Access-Control-Allow-Methods" -> settings.corsMethods.map(_.name).mkString(", "),
          "Access-Control-Allow-Headers" -> settings.corsHeaders.mkString(", ")
        )
      )
    )

  private def withCors(request: HttpRequest, response: HttpResponse): HttpResponse =
    request.header("origin").filter(origin => settings.corsOrigins.contains(origin) || settings.corsOrigins.contains("*")).fold(
      response
    )(origin => response.withHeader("Access-Control-Allow-Origin", origin).withHeader("Vary", "Origin"))

  private def logged(request: HttpRequest, response: HttpResponse, millis: Long): IO[Unit] =
    IO.whenA(settings.accessLog)(
      logF.info(s"${request.method.name} ${request.path} -> ${response.status.code} in $millis ms${headersOf(request)}")
    )

  private def measured(request: HttpRequest, response: HttpResponse, took: FiniteDuration): IO[Unit] =
    durations.recordDuration(
      took,
      "method" -> request.method.name,
      "route"  -> router.templateOf(request).getOrElse(WebPipeline.unmatched),
      "status" -> response.status.code.toString
    )

  private def headersOf(request: HttpRequest): String =
    if (!settings.accessLogHeaders) ""
    else
      request.headers.toList.sortBy(_._1).map((name, value) =>
        s"$name: ${if (settings.secretHeaders.contains(name)) "***" else value}"
      )
        .mkString(" [", ", ", "]")
}

/** Creates the pipeline. */
object WebPipeline {

  /** The name of the histogram of the durations of requests. */
  val durationsName: String = "http_server_request_duration_seconds"

  /** The route tag of a request that no endpoint serves, so unknown paths do not multiply the series. */
  val unmatched: String = "<unmatched>"

  /** A pipeline that records the durations of requests through `metrics`. */
  def apply(settings: WebSettings, filters: List[HttpFilter], router: WebRouter, metrics: Metrics): WebPipeline =
    WebPipeline(settings, filters, router, metrics.histogram(durationsName, "Durations of HTTP requests to the endpoints", "s"))
}
