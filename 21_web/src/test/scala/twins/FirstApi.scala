package dev.coilix.web
package twins

import cats.effect.IO
import dev.coilix.security.Public

/** One trait that serves `/twins`. */
@HttpApi("/twins")
trait FirstApi derives HttpEndpoints {
  @Get("")
  @Public
  def list(): IO[String]
}
