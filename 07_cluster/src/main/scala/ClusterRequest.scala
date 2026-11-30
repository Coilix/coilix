package dev.coilix.cluster

/**
 * A request as a [[dev.coilix.cluster.ClusterTransport]] carries it between replicas.
 *
 * @param endpoint
 *   the name of the endpoint
 * @param from
 *   the replica that sends it
 * @param payload
 *   the request written by the codec of the endpoint
 */
final case class ClusterRequest(endpoint: String, from: Member, payload: Array[Byte])
