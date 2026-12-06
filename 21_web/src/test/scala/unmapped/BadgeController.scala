package dev.coilix.web
package unmapped

import cats.effect.IO
import dev.coilix.annotation.Controller

/** Serves [[dev.coilix.web.unmapped.BadgeApi]]. */
@Controller
final class BadgeController extends BadgeApi {
  override def mine(badge: Badge): IO[String] = IO.pure(badge.number.toString)
}
