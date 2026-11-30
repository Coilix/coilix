package dev.coilix.processing

import cats.effect.IO

/**
 * A processor that handles the elements of its source in batches, for example to write them with one bulk request, with
 * failures handled per element by [[dev.coilix.processing.ElementProcessor.failures]].
 *
 * Coilix groups the elements as [[dev.coilix.processing.BatchProcessor.batching]] says and calls
 * [[dev.coilix.processing.BatchProcessor.process]] with each batch. The elements that the
 * [[dev.coilix.processing.BatchResult]] lists as failed go through the [[dev.coilix.processing.FailureHandling]] one by one: a
 * retry or a pause calls `process` again with that element alone, and skipped elements and dead letters are left out. When
 * `process` fails as a whole, every element of the batch failed with its error. Then the whole batch is acknowledged with
 * [[dev.coilix.processing.BatchProcessor.acknowledge]], and the next batch follows:
 *
 * ```scala
 * @Processor
 * final class OrderIndexing(feed: OrderFeed, index: SearchIndex) extends BatchProcessor[Order] {
 *   override val id: ShopProcessor = ShopProcessor.OrderIndexing
 *
 *   override def source(shard: Shard): Stream[IO, Order] = feed.orders(shard.slots)
 *
 *   override def batching: Batching = Batching(maxSize = 200, maxWait = 2.seconds)
 *
 *   override def process(orders: List[Order], context: BatchContext): IO[BatchResult[Order]] =
 *     index.bulk(orders).map(response => BatchResult(response.rejected.map(item => item.order -> item.error)))
 *
 *   override def failures: FailureHandling = FailureHandling.on[RejectedDocumentException](FailureDecision.DeadLetter)
 * }
 * ```
 *
 * @tparam A
 *   the type of the elements
 */
trait BatchProcessor[A] extends ElementProcessor[A] {

  /** Processes the batch and tells which elements failed. */
  def process(batch: List[A], context: BatchContext): IO[BatchResult[A]]

  /**
   * Tells the source that the batch is done, after its failed elements were handled, in the order of the source. Nothing by
   * default, for sources that need no acknowledgement.
   */
  def acknowledge(batch: List[A], context: BatchContext): IO[Unit] = IO.unit

  /** How the elements are grouped, at most 500 elements or 1 second by default. */
  def batching: Batching = Batching()

  override def problems: List[String] = batching.problems
}
