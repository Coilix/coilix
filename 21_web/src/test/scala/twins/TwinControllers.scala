package dev.coilix.web
package twins

import cats.effect.IO
import dev.coilix.annotation.Controller

/** A controller of both traits, which serve the same route. */
@Controller
final class TwinControllers extends FirstApi with SecondApi {
  override def list(): IO[String] = IO.pure("first")

  override def all(): IO[String] = IO.pure("second")
}
