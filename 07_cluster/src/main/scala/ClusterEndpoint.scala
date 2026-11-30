package dev.coilix.cluster

import dev.coilix.common.proto.ProtoCodec

/**
 * An operation that replicas offer to each other: its name, unique in the application, and the protobuf codecs of its request
 * and its response, so replicas of different versions understand each other while the fields keep their numbers.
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
final case class ClusterEndpoint[Req, Res](name: String)(using val requests: ProtoCodec[Req], val responses: ProtoCodec[Res])
