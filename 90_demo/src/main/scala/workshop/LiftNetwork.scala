package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Component
import dev.coilix.annotation.Slf4s
import dev.coilix.cluster.Cluster
import dev.coilix.cluster.ClusterError
import dev.coilix.cluster.Member

/**
 * The free lifts of all workshops, which run as replicas of the demo: it asks every replica, this one included, through the
 * cluster and adds up the answers. A workshop that does not answer is left out and logged.
 */
@Component
@Slf4s
final class LiftNetwork(cluster: Cluster) {

  /** The free lifts of every workshop that answers. */
  def freeLifts: IO[Int] =
    cluster.client.broadcast(LiftEndpoints.FreeLifts, ()).flatMap(answers => logged(answers).as(total(answers)))

  private def logged(answers: Map[Member, Either[ClusterError, Int]]): IO[Unit] =
    answers.values.toList.traverse_(_.left.toOption.traverse_(error =>
      logF.warn(s"A workshop did not tell its free lifts: ${error.message}")
    ))

  private def total(answers: Map[Member, Either[ClusterError, Int]]): Int = answers.values.toList.flatMap(_.toOption).sum
}
