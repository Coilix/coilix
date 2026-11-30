package dev.coilix.cluster
package cache

import cats.effect.IO
import dev.coilix.annotation.Component
import java.util.UUID

@Component
final class ForgetHandler(cache: TokenCache) extends ClusterHandler[UUID, Unit] {
  override def endpoint: ClusterEndpoint[UUID, Unit] = CacheEndpoints.Forget

  override def handle(request: UUID, from: Member): IO[Unit] = IO(cache.forget(request, from.index))
}
