package dev.coilix.cluster

import cats.effect.IO

/**
 * Answers the requests of a [[dev.coilix.cluster.ClusterEndpoint]] that other replicas, or this replica, send. Every bean that
 * implements it serves its endpoint once the context has started; two handlers of one endpoint stop the startup.
 *
 * ```scala
 * @Component
 * final class InvalidateCacheHandler(cache: TokenCache) extends ClusterHandler[InvalidateCache, Unit] {
 *   override def endpoint: ClusterEndpoint[InvalidateCache, Unit] = CacheEndpoints.Invalidate
 *
 *   override def handle(request: InvalidateCache, from: Member): IO[Unit] = cache.invalidate(request.user)
 * }
 * ```
 *
 * A failure of `handle` reaches the caller as [[dev.coilix.cluster.ClusterError.HandlerFailed]].
 *
 * @tparam Req
 *   the type of the requests
 * @tparam Res
 *   the type of the responses
 */
trait ClusterHandler[Req, Res] {

  /** The endpoint this handler serves. */
  def endpoint: ClusterEndpoint[Req, Res]

  /** The response to `request` from the replica `from`. */
  def handle(request: Req, from: Member): IO[Res]
}
