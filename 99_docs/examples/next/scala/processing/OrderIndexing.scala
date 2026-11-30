package com.example
package processing

import cats.effect.IO
import dev.coilix.processing.BatchContext
import dev.coilix.processing.BatchProcessor
import dev.coilix.processing.BatchResult
import dev.coilix.processing.Batching
import dev.coilix.processing.FailureDecision
import dev.coilix.processing.FailureHandling
import dev.coilix.processing.Shard
import dev.coilix.processing.annotation.Processor
import fs2.Stream
import scala.concurrent.duration.DurationInt

@Processor
final class OrderIndexing(index: SearchIndex) extends BatchProcessor[String] {
  override val id: ShopProcessor = ShopProcessor.OrderIndexing

  override def source(shard: Shard): Stream[IO, String] = Stream("order-1", "order-2-draft", "order-3")

  override def batching: Batching = Batching(maxSize = 100, maxWait = 200.millis)

  override def process(orders: List[String], context: BatchContext): IO[BatchResult[String]] =
    index.bulk(orders).map(BatchResult(_))

  override def failures: FailureHandling = FailureHandling.on[DraftOrderException](FailureDecision.Skip)
}
