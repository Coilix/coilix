package dev.coilix.cluster

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.common.ResourceIO

/**
 * The transport of `coilix.cluster.transport = none`, the default: the replica knows its identity but talks to no other
 * replica, so every call to another replica gives `Unreachable`.
 */
case object NoClusterTransport extends ClusterTransport {

  override def members: IO[List[Member]] = IO.pure(Nil)

  override def send(target: Member, request: ClusterRequest): IO[ClusterReply] =
    IO.pure(ClusterReply.Unreachable("the cluster has no transport, set coilix.cluster.transport"))

  override def serve(self: Member, receiver: ClusterRequest => IO[ClusterReply]): ResourceIO[Unit] = Resource.unit
}
