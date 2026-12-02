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
 * Each count also goes to the [[dev.coilix.processing.ProcessingInstruments]], so the metrics of the application show it
 * with the tags of the shard.
 *
 * @param counters
 *   the current counters
 * @param instruments
 *   the exported metrics of all shards
 * @param tags
 *   the tags of this shard in the exported metrics
 */
case class ShardMetrics(
  counters:    Ref[IO, ShardCounters],
  instruments: ProcessingInstruments  = ProcessingInstruments.noop,
  tags:        List[(String, String)] = Nil
) {

  /** The counters as they are now. */
  def snapshot: IO[ShardCounters] = counters.get

  /** Counts `count` elements taken from the source. */
  def recordReceived(count: Long): IO[Unit] =
    counters.update(current => current.copy(received = current.received + count)) *> instruments.received.add(count, tags*)

  /** Counts `count` processed elements. */
  def recordProcessed(count: Long): IO[Unit] =
    IO.realTimeInstant.flatMap(now =>
      counters.update(current => current.copy(processed = current.processed + count, lastProcessed = Some(now)))
    ) *> instruments.processed.add(count, tags*)

  /** Counts a step of an element repeated by [[dev.coilix.processing.FailureDecision.Retry]]. */
  def recordRetried: IO[Unit] =
    counters.update(current => current.copy(retried = current.retried + 1)) *> instruments.retried.increment(tags*)

  /** Counts a pause of the shard by [[dev.coilix.processing.FailureDecision.Pause]]. */
  def recordPaused: IO[Unit] =
    counters.update(current => current.copy(paused = current.paused + 1)) *> instruments.paused.increment(tags*)

  /** Counts an element dropped by [[dev.coilix.processing.FailureDecision.Skip]]. */
  def recordSkipped: IO[Unit] =
    counters.update(current => current.copy(skipped = current.skipped + 1)) *> instruments.skipped.increment(tags*)

  /** Counts an element sent to the [[dev.coilix.processing.DeadLetterQueue]]. */
  def recordDeadLettered: IO[Unit] =
    counters.update(current => current.copy(deadLettered = current.deadLettered + 1)) *> instruments.deadLettered.increment(tags*)

  /** Runs `work`, and when it succeeds counts `count` processed elements and the time it took. */
  def timed[A](work: IO[A], count: Long): IO[A] =
    work.timed.flatMap((took, result) => recordStep(took, count).as(result))

  private def recordStep(took: FiniteDuration, count: Long): IO[Unit] =
    recordProcessed(count) *> counters.update(current => current.copy(processingTime = current.processingTime.adding(took))) *>
      instruments.steps.recordDuration(took, tags*)
}

/** Creation of [[dev.coilix.processing.ShardMetrics]]. */
object ShardMetrics {

  /** Counters of a shard that has done nothing yet, which are not exported. */
  def create: IO[ShardMetrics] = Ref.of[IO, ShardCounters](ShardCounters.none).map(ShardMetrics(_))

  /** Counters of the shard `shard` of `processor` that has done nothing yet, exported through `instruments`. */
  def create(processor: ProcessorId, shard: Int, instruments: ProcessingInstruments): IO[ShardMetrics] =
    Ref.of[IO, ShardCounters](ShardCounters.none).map(
      ShardMetrics(_, instruments, List("processor" -> processor.name, "shard" -> shard.toString))
    )
}
