package dev.coilix.cluster

/**
 * An operation that replicas offer to each other: its name, unique in the application, and the codecs of its request and its
 * response.
 *
 * ```scala
 * object CacheEndpoints {
 *   val Invalidate: ClusterEndpoint[InvalidateCache, Unit] = ClusterEndpoint("cache.invalidate")
 * }
 * ```
 *
 * @param name
 *   the name under which the replicas find the [[dev.coilix.cluster.ClusterHandler]]
 * @param requests
 *   the codec of the requests
 * @param responses
 *   the codec of the responses
 * @tparam Req
 *   the type of the requests
 * @tparam Res
 *   the type of the responses
 */
final case class ClusterEndpoint[Req, Res](name: String)(using val requests: ClusterCodec[Req], val responses: ClusterCodec[Res])
