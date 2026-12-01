package dev.coilix.web

import cats.effect.IO

/**
 * A bean that every request to the endpoints passes through, in the order of `@Order`, after the request identifier and CORS
 * and before the endpoint, for example to log or to add headers:
 *
 * ```scala
 * @Component
 * @Order(10)
 * case class ApiVersion() extends HttpFilter {
 *   override def filter(request: HttpRequest, next: HttpRequest => IO[HttpResponse]): IO[HttpResponse] =
 *     next(request).map(_.withHeader("Api-Version", "1"))
 * }
 * ```
 */
trait HttpFilter {

  /** Whether the filter applies to the request; every request by default. */
  def appliesTo(request: HttpRequest): Boolean = true

  /** The response to the request, usually from `next` with the request or a changed one. */
  def filter(request: HttpRequest, next: HttpRequest => IO[HttpResponse]): IO[HttpResponse]
}
