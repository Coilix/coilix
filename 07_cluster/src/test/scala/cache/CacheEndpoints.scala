package dev.coilix.cluster
package cache

import java.util.UUID

object CacheEndpoints {
  val Invalidate: ClusterEndpoint[InvalidateCache, Int] = ClusterEndpoint("cache.invalidate")

  val Forget: ClusterEndpoint[UUID, Unit] = ClusterEndpoint("cache.forget")

  val Slow: ClusterEndpoint[String, String] = ClusterEndpoint("cache.slow")

  val Broken: ClusterEndpoint[String, String] = ClusterEndpoint("cache.broken")

  val Unknown: ClusterEndpoint[String, String] = ClusterEndpoint("cache.unknown")
}
