package dev.coilix.web
package twins

import cats.effect.IO
import dev.coilix.security.Public

/** Another trait that serves `/twins` too. */
@HttpApi("/twins")
trait SecondApi derives HttpEndpoints {
  @Get("")
  @Public
  def all(): IO[String]
}
