package dev.coilix.elasticsearch

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.cluster.Cluster
import dev.coilix.cluster.ClusterEndpoint
import dev.coilix.cluster.ClusterError
import dev.coilix.cluster.Member

/**
 * Tells every replica that something it keeps in memory is out of date, and waits until each has answered or the request
 * timeout of the cluster has passed. A replica that does not answer is logged and does not fail the write that caused the
 * message; a replica that runs without this module has nothing to forget.
 *
 * @param cluster
 *   the replicas, or `None` in a context without the `cluster` module
 */
@Slf4s
case class ReplicaBroadcast(cluster: Option[Cluster]) {

  /** Sends `request` to `endpoint` on every replica. */
  def send[Req](endpoint: ClusterEndpoint[Req, Unit], request: Req): IO[Unit] =
    cluster.traverse_(replicas => sent(replicas, endpoint, request))

  private def sent[Req](replicas: Cluster, endpoint: ClusterEndpoint[Req, Unit], request: Req): IO[Unit] =
    replicas.client
      .broadcast(endpoint, request)
      .flatMap(answers => reported(endpoint.name, answers - replicas.self))
      .handleErrorWith(error => logF.warn(s"The replicas were not told about ${endpoint.name}", error))

  private def reported(endpoint: String, answers: Map[Member, Either[ClusterError, Unit]]): IO[Unit] =
    answers.values.toList.flatMap(_.left.toOption).traverse_ {
      case _: ClusterError.NoHandler => IO.unit
      case error => logF.warn(s"A replica did not take $endpoint: ${error.text}")
    }
}
