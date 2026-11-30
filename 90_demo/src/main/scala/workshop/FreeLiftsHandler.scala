package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.cluster.ClusterEndpoint
import dev.coilix.cluster.ClusterHandler
import dev.coilix.cluster.Member

/** Tells other workshops how many lifts of this one are free, from the [[dev.coilix.demo.workshop.LiftBoard]]. */
@Component
final class FreeLiftsHandler(board: LiftBoard) extends ClusterHandler[Unit, Int] {

  override def endpoint: ClusterEndpoint[Unit, Int] = LiftEndpoints.FreeLifts

  override def handle(request: Unit, from: Member): IO[Int] = IO(board.free)
}
