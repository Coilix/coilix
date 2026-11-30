package dev.coilix.cluster

import cats.effect.IO
import cats.effect.Ref
import cats.effect.Resource
import dev.coilix.common.ResourceIO

/**
 * The transport of `coilix.cluster.transport = in-memory`: contexts in one JVM that share this network reach each other
 * without sockets, for tests of several replicas. Each context of a test gets the same network as a bean:
 *
 * ```scala
 * InMemoryClusterNetwork.create.flatMap(network => replicas(3).map(_.addBean(network)).parTraverse(...))
 * ```
 *
 * Without such a bean every context gets a network of its own.
 *
 * @param nodes
 *   the serving replicas by their index, with their receivers
 */
case class InMemoryClusterNetwork(nodes: Ref[IO, Map[Int, (Member, ClusterRequest => IO[ClusterReply])]])
    extends ClusterTransport {

  override def members: IO[List[Member]] = nodes.get.map(_.values.map(_._1).toList.sortBy(_.index))

  override def send(target: Member, request: ClusterRequest): IO[ClusterReply] =
    nodes.get.flatMap(_.get(target.index).fold(IO.pure(ClusterReply.Unreachable(s"replica ${target.index} does not serve")))(
      (_, receiver) => receiver(request)
    ))

  override def serve(self: Member, receiver: ClusterRequest => IO[ClusterReply]): ResourceIO[Unit] =
    Resource.make(joined(self, receiver))(_ => nodes.update(_ - self.index))

  private def joined(self: Member, receiver: ClusterRequest => IO[ClusterReply]): IO[Unit] =
    nodes
      .modify(current =>
        if (current.contains(self.index)) (current, false) else (current.updated(self.index, (self, receiver)), true)
      )
      .flatMap(added =>
        IO.raiseUnless(added)(ReplicaIdentityException(s"Replica ${self.index} already serves on this in-memory network"))
      )
}

/** Creation of [[dev.coilix.cluster.InMemoryClusterNetwork]]s. */
object InMemoryClusterNetwork {

  /** A network that no replica serves on yet. */
  def create: IO[InMemoryClusterNetwork] =
    Ref.of[IO, Map[Int, (Member, ClusterRequest => IO[ClusterReply])]](Map.empty).map(InMemoryClusterNetwork(_))
}
