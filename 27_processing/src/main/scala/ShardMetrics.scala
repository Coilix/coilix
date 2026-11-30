package dev.coilix.processing

import cats.effect.IO
import cats.effect.Ref
import scala.concurrent.duration.FiniteDuration

/**
 * The counters of one shard, given to its processor as [[dev.coilix.processing.Shard.metrics]] and kept across the restarts
 * of its worker. They appear in the [[dev.coilix.processing.ShardStatus]] that [[dev.coilix.processing.ProcessorManager.status]]
 * returns.
 *
 * A [[dev.coilix.processing.StreamProcessor]] counts the elements its flow takes from the source, and a Kafka processor also
 * counts the offsets its flow emits as processed. Other processors report their own work:
 *
 * ```scala
 * override def run(shard: Shard): IO[Unit] =
 *   shard.stopRequested.ifM(IO.unit, shard.metrics.timed(exportNext(shard.slots), count = 1) *> run(shard))
 * ```
 *
 * @param counters
 *   the current counters
 */
case class ShardMetrics(counters: Ref[IO, ShardCounters]) {

  /** The counters as they are now. */
  def snapshot: IO[ShardCounters] = counters.get

  /** Counts `count` elements taken from the source. */
  def recordReceived(count: Long): IO[Unit] =
    counters.update(current => current.copy(received = current.received + count))

  /** Counts `count` processed elements. */
  def recordProcessed(count: Long): IO[Unit] =
    IO.realTimeInstant.flatMap(now =>
      counters.update(current => current.copy(processed = current.processed + count, lastProcessed = Some(now)))
    )

  /** Counts a step of an element repeated by [[dev.coilix.processing.FailureDecision.Retry]]. */
  def recordRetried: IO[Unit] = counters.update(current => current.copy(retried = current.retried + 1))

  /** Counts a pause of the shard by [[dev.coilix.processing.FailureDecision.Pause]]. */
  def recordPaused: IO[Unit] = counters.update(current => current.copy(paused = current.paused + 1))

  /** Counts an element dropped by [[dev.coilix.processing.FailureDecision.Skip]]. */
  def recordSkipped: IO[Unit] = counters.update(current => current.copy(skipped = current.skipped + 1))

  /** Counts an element sent to the [[dev.coilix.processing.DeadLetterQueue]]. */
  def recordDeadLettered: IO[Unit] = counters.update(current => current.copy(deadLettered = current.deadLettered + 1))

  /** Runs `work`, and when it succeeds counts `count` processed elements and the time it took. */
  def timed[A](work: IO[A], count: Long): IO[A] =
    work.timed.flatMap((took, result) => recordStep(took, count).as(result))

  private def recordStep(took: FiniteDuration, count: Long): IO[Unit] =
    recordProcessed(count) *> counters.update(current => current.copy(processingTime = current.processingTime.adding(took)))
}

/** Creation of [[dev.coilix.processing.ShardMetrics]]. */
object ShardMetrics {

  /** Counters of a shard that has done nothing yet. */
  def create: IO[ShardMetrics] = Ref.of[IO, ShardCounters](ShardCounters.none).map(ShardMetrics(_))
}
