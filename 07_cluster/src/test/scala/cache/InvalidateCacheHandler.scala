package dev.coilix.cluster
package cache

import cats.effect.IO
import dev.coilix.annotation.Component

@Component
final class InvalidateCacheHandler(cache: TokenCache) extends ClusterHandler[InvalidateCache, Int] {
  override def endpoint: ClusterEndpoint[InvalidateCache, Int] = CacheEndpoints.Invalidate

  override def handle(request: InvalidateCache, from: Member): IO[Int] = IO(cache.invalidate(request.user, from.index))
}
