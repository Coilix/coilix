package dev.coilix.web
package garage

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.annotation.Order

/** Marks responses to the bays, inside the stamp filter. */
@Component
@Order(10)
final class TraceFilter extends HttpFilter {
  override def appliesTo(request: HttpRequest): Boolean = request.path.startsWith("/garage/bays")

  override def filter(request: HttpRequest, next: HttpRequest => IO[HttpResponse]): IO[HttpResponse] =
    next(request).map(_.withHeader("X-Trace", "trace"))
}
