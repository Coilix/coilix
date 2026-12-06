package dev.coilix.web
package unmapped

import cats.effect.IO

/** An endpoint that takes a badge, which no principal mapper makes. */
@HttpApi("/badges")
trait BadgeApi derives HttpEndpoints {
  @Get("/mine")
  def mine(@Context badge: Badge): IO[String]
}
