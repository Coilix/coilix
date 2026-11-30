package dev.coilix.cluster
package cache

import cats.effect.IO
import dev.coilix.annotation.Component
import scala.concurrent.duration.DurationInt

@Component
final class SlowHandler extends ClusterHandler[String, String] {
  override def endpoint: ClusterEndpoint[String, String] = CacheEndpoints.Slow

  override def handle(request: String, from: Member): IO[String] = IO.sleep(1.second).as(request)
}
