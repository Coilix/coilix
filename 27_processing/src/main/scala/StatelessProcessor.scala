package dev.coilix.processing

import cats.effect.IO
import fs2.Stream

/**
 * A processor that handles the elements of its source one by one, with failures handled per element by
 * [[dev.coilix.processing.StatelessProcessor.failures]].
 *
 * Every element goes through [[dev.coilix.processing.StatelessProcessor.process]] and then
 * [[dev.coilix.processing.StatelessProcessor.acknowledge]]. A failed step is retried, paused, skipped, sent to the
 * [[dev.coilix.processing.DeadLetterQueue]], restarts the worker or stops the shard, as the
 * [[dev.coilix.processing.FailureHandling]] decides, and other shards keep working. Stopping the shard ends the source like in
 * a [[dev.coilix.processing.StreamProcessor]]: the element being processed and the elements already read are processed first.
 * Processed elements are counted in [[dev.coilix.processing.Shard.metrics]], with the retries, pauses, skipped elements and
 * dead letters:
 *
 * ```scala
 * import dev.coilix.processing.FailureDecision.*
 *
 * @Processor
 * final class PaymentBooking(feed: PaymentFeed, ledger: Ledger) extends StatelessProcessor[Payment] {
 *   override val id: ShopProcessor = ShopProcessor.PaymentBooking
 *
 *   override def source(shard: Shard): Stream[IO, Payment] = feed.payments(shard.slots)
 *
 *   override def process(payment: Payment, context: ElementContext): IO[Unit] = ledger.book(payment)
 *
 *   override def elementId(payment: Payment): String = payment.id.toString
 *
 *   override def failures: FailureHandling =
 *     FailureHandling
 *       .on[LedgerOfflineException](retry(Backoff.exponential(1.second, 30.seconds)).upTo(5).thenPause(1.minute))
 *       .on[InvalidPaymentException](DeadLetter)
 * }
 * ```
 *
 * @tparam A
 *   the type of the elements
 */
trait StatelessProcessor[A] extends ProcessorDefinition {

  /** The elements of the shard, read until the source ends or the shard stops. */
  def source(shard: Shard): Stream[IO, A]

  /** Processes one element. */
  def process(element: A, context: ElementContext): IO[Unit]

  /**
   * Tells the source that the element is done, after it was processed, skipped or sent to the dead letter queue. Nothing by
   * default, for sources that need no acknowledgement.
   */
  def acknowledge(element: A, context: ElementContext): IO[Unit] = IO.unit

  /**
   * A stable identifier of the element, which counts its deliveries for
   * [[dev.coilix.processing.FailureHandling.poisonAfter]] and names it in logs and dead letters. The text of the element by
   * default; override it for large elements or ones with secrets, for example with the topic, partition and offset of a record.
   */
  def elementId(element: A): String = element.toString

  /** How failures are handled, [[dev.coilix.processing.FailureHandling.default]] by default. */
  def failures: FailureHandling = FailureHandling.default
}
