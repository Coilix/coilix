package dev.coilix.cluster
package cache

import cats.effect.IO
import dev.coilix.annotation.Component

@Component
final class BrokenHandler extends ClusterHandler[String, String] {
  override def endpoint: ClusterEndpoint[String, String] = CacheEndpoints.Broken

  override def handle(request: String, from: Member): IO[String] = IO.raiseError(IllegalStateException(s"cannot $request"))
}
