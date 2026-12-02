package dev.coilix.processing

import cats.effect.Deferred
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.cluster.Member
import fs2.concurrent.SignallingRef
import scala.concurrent.duration.FiniteDuration

/**
 * One shard of a processor that runs on this replica: its index, its slots, the replica that runs it and the signal that
 * stops it.
 *
 * The manager gives a new `Shard` to every start of the shard's worker. A processor checks
 * [[dev.coilix.processing.Shard.stopRequested]] between steps, or waits on [[dev.coilix.processing.Shard.stopped]], to end
 * its work when the shard stops:
 *
 * ```scala
 * override def run(shard: Shard): IO[Unit] =
 *   shard.stopRequested.ifM(IO.unit, exportNext(shard.slots) *> run(shard))
 * ```
 *
 * @param processor
 *   the identifier of the processor
 * @param slots
 *   the index of the shard, the number of shards and the slots of the shard
 * @param replica
 *   the replica that runs the shard
 * @param stopSignal
 *   completed when the shard is asked to stop
 * @param metrics
 *   the counters of the shard, the same for every start of its worker on this replica
 * @param drainTimeout
 *   how long the work may run after the stop signal before it is cancelled, from `drain-timeout` of the processor; without it
 *   half of the stop timeout
 * @param deliveries
 *   the deliveries of the elements of a [[dev.coilix.processing.StatelessProcessor]] that are not done yet, the same for every
 *   start of its worker on this replica
 * @param pauseSignal
 *   whether the shard is paused through the [[dev.coilix.processing.ProcessorManager]], the same for every start of its
 *   worker
 * @param failures
 *   the failure handling of a [[dev.coilix.processing.StatelessProcessor]] after its configuration, which takes precedence
 *   over [[dev.coilix.processing.StatelessProcessor.failures]]
 */
case class Shard(
  processor:    ProcessorId,
  slots:        SlotSet,
  replica:      Member,
  stopSignal:   Deferred[IO, Unit],
  metrics:      ShardMetrics,
  drainTimeout: Option[FiniteDuration],
  deliveries:   DeliveryCounts,
  pauseSignal:  SignallingRef[IO, Boolean],
  failures:     Option[FailureHandling] = None
) {

  /** The index of the shard, from 0 until [[dev.coilix.processing.Shard.count]]. */
  def index: Int = slots.shard

  /** The number of shards of the processor. */
  def count: Int = slots.shardCount

  /** Whether the slot belongs to this shard. */
  def owns(slot: Int): Boolean = slots.contains(slot)

  /** Whether the shard is stopping, so the processor should finish its current step and end. */
  def stopRequested: IO[Boolean] = stopSignal.tryGet.map(_.isDefined)

  /** Completes when the shard is asked to stop. */
  def stopped: IO[Unit] = stopSignal.get

  /** The same shard for a new start of its worker: a new stop signal, the same counters and deliveries. */
  def renewed: IO[Shard] = Deferred[IO, Unit].map(signal => copy(stopSignal = signal))

  /** Whether the shard is paused, so its source is held; an `IOProcessor` checks it between steps itself. */
  def paused: IO[Boolean] = pauseSignal.get

  /** Completes when the shard is not paused, at once when it is running. */
  def awaitResumed: IO[Unit] = pauseSignal.waitUntil(!_)

  /** Asks the processor to stop its work on this shard. Asking again does nothing. */
  def requestStop: IO[Unit] = stopSignal.complete(()).void

  /** The name of the processor with the index of the shard, such as `invoice-export#2`. */
  override def toString: String = s"${processor.name}#$index"
}

/** Creation of [[dev.coilix.processing.Shard]] values. */
object Shard {

  /**
   * A shard that is not stopping yet and has done nothing, with the `drain-timeout` and failure handling of its processor,
   * whose counters go to `instruments`.
   */
  def create(
    processor:    ProcessorId,
    slots:        SlotSet,
    replica:      Member,
    drainTimeout: Option[FiniteDuration]  = None,
    failures:     Option[FailureHandling] = None,
    instruments:  ProcessingInstruments   = ProcessingInstruments.noop
  ): IO[Shard] =
    (
      Deferred[IO, Unit],
      ShardMetrics.create(processor, slots.shard, instruments),
      DeliveryCounts.create,
      SignallingRef[IO, Boolean](false)
    ).mapN((signal, metrics, deliveries, pause) =>
      Shard(processor, slots, replica, signal, metrics, drainTimeout, deliveries, pause, failures)
    )
}
