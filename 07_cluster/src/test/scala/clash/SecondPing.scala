package dev.coilix.cluster
package clash

import cats.effect.IO
import dev.coilix.annotation.Component

@Component
final class SecondPing extends ClusterHandler[String, String] {
  override def endpoint: ClusterEndpoint[String, String] = ClusterEndpoint("ping")

  override def handle(request: String, from: Member): IO[String] = IO.pure("second")
}
