package dev.coilix.elasticsearch

import cats.effect.IO
import dev.coilix.cluster.ClusterEndpoint
import dev.coilix.cluster.ClusterHandler
import dev.coilix.cluster.Member

/** Drops the numbers that this replica took in advance from a counter that another replica reset. */
case class DiscardNumbersHandler(blocks: SequenceBlocks) extends ClusterHandler[DiscardNumbers, Unit] {

  override def endpoint: ClusterEndpoint[DiscardNumbers, Unit] = ElasticsearchEndpoints.Discard

  override def handle(request: DiscardNumbers, from: Member): IO[Unit] = blocks.discard(request.counter)
}
