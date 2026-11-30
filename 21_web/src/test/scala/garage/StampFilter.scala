package dev.coilix.web
package garage

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.annotation.Order

/** Stamps every response of the garage, around the trace filter, so it sees its mark. */
@Component
@Order(5)
final class StampFilter extends HttpFilter {
  override def filter(request: HttpRequest, next: HttpRequest => IO[HttpResponse]): IO[HttpResponse] =
    next(request).map(response =>
      response.withHeader("X-Stamp", response.header("x-trace").fold("stamp")(trace => s"$trace,stamp"))
    )
}
