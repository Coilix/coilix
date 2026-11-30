package dev.coilix.processing

import cats.effect.IO
import cats.effect.Ref
import cats.effect.std.Semaphore
import cats.syntax.all.*
import fs2.Pipe
import fs2.Stream
import java.time.Duration as JavaDuration
import java.time.Instant
import scala.concurrent.duration.DurationLong
import scala.concurrent.duration.FiniteDuration

/**
 * The work of a [[dev.coilix.processing.StatefulProcessor]] on one shard.
 *
 * It opens the store of the shard, then runs every element through its step, stores the state, emits the results and
 * acknowledges the element in the order of the source, each stage under the [[dev.coilix.processing.ElementRecovery]]. Elements
 * of the same key go one after another; a tick takes every permit of a semaphore, so it runs while no element is processed. A
 * store that cannot be opened stops the shard as `Failed`.
 */
private[processing] case class StatefulRun[A, K, S, R](
  processor: StatefulProcessor[A, K, S, R],
  shard:     Shard,
  recovery:  ElementRecovery
) {

  private val tickKey = "\u0000tick"

  /** Runs the work until the source ends, the shard stops or a decision ends it. */
  def run: IO[Unit] =
    (opened, Semaphore[IO](processor.parallelism.toLong)).tupled.flatMap((store, permits) =>
      ShardStream.run(shard, processor.source(shard), flow(store, permits))
    )

  private def opened: IO[StateStore[K, S]] =
    processor.store(shard).handleErrorWith(error => IO.raiseError(ElementFailedException(FailureStage.State, error, true)))

  private def flow(store: StateStore[K, S], permits: Semaphore[IO]): Pipe[IO, A, Unit] =
    elements => withTicks(elements.evalMap(delivered).map(Right(_))).through(keyed(store, permits)).unNone.evalMap(acknowledged)

  private def keyed(
    store:   StateStore[K, S],
    permits: Semaphore[IO]
  ): Pipe[IO, Either[Unit, (A, ElementContext)], Option[(A, ElementContext)]] =
    Concurrency
      .perKey(processor.parallelism)(keyOf)
      .through[Either[Unit, (A, ElementContext)], Option[(A, ElementContext)]](identity)(handled(store, permits))

  private def withTicks(events: Stream[IO, Either[Unit, (A, ElementContext)]]): Stream[IO, Either[Unit, (A, ElementContext)]] =
    processor.tick.fold(events)(interval => events.mergeHaltL(Stream.awakeEvery[IO](interval).as(Left(()))))

  private def keyOf(event: Either[Unit, (A, ElementContext)]): String =
    event.fold(_ => tickKey, (element, _) => processor.key(element).toString)

  private def delivered(element: A): IO[(A, ElementContext)] = {
    val elementId = processor.elementId(element)
    shard.deliveries.delivered(elementId).map(delivery => (element, ElementContext(shard, elementId, delivery, 1)))
  }

  private def handled(store: StateStore[K, S], permits: Semaphore[IO])(
    event:                  Either[Unit, (A, ElementContext)]
  ): IO[Option[(A, ElementContext)]] =
    event.fold(
      _                  => exclusive(permits)(visited(store)).as(None),
      (element, context) => permits.permit.use(_ => changed(store, element, context)).as(Some((element, context)))
    )

  private def exclusive(permits: Semaphore[IO])(work: IO[Unit]): IO[Unit] = {
    val all = processor.parallelism.toLong
    (permits.acquireN(all) *> work).guarantee(permits.releaseN(all))
  }

  private def changed(store: StateStore[K, S], element: A, context: ElementContext): IO[Unit] = {
    val key = processor.key(element)
    Ref.of[IO, Option[Step[S, R]]](None).flatMap { result =>
      recovery.attempted(FailedStep(FailureStage.Process, element, stepped(store, key, element, result)), context) *>
        result.get.flatMap(_.traverse_(applied(store, key, _, element, context)))
    }
  }

  private def stepped(store: StateStore[K, S], key: K, element: A, result: Ref[IO, Option[Step[S, R]]])(
    context: ElementContext
  ): IO[Unit] =
    shard.metrics.timed(current(store, key).flatMap(processor.step(_, element, context)).flatMap(step => result.set(Some(step))), 1)

  private def current(store: StateStore[K, S], key: K): IO[S] =
    store.get(key).map(_.getOrElse(processor.initial(key)))

  private def applied[B](store: StateStore[K, S], key: K, step: Step[S, R], subject: B, context: ElementContext): IO[Unit] =
    recovery.attempted(FailedStep(FailureStage.State, subject, _ => saved(store, key, step)), context) *>
      IO.whenA(step.emitted.nonEmpty)(
        recovery.attempted(FailedStep(FailureStage.Emit, subject, _ => processor.emit(step.emitted, shard)), context)
      )

  private def saved(store: StateStore[K, S], key: K, step: Step[S, R]): IO[Unit] =
    step.state.fold(store.remove(key))(state => IO.whenA(step.stored)(store.put(key, state)))

  private def visited(store: StateStore[K, S]): IO[Unit] =
    (IO.realTimeInstant, store.entries).tupled.flatMap((now, entries) => entries.traverse_(visitedOne(store, now, _)))

  private def visitedOne(store: StateStore[K, S], now: Instant, entry: StoredState[K, S]): IO[Unit] = {
    val idle    = idleFor(entry.updatedAt, now)
    val context = ElementContext(shard, s"tick of ${entry.key}", 1, 1)
    if (processor.retention.removable(entry.state, idle))
      recovery.attempted(FailedStep(FailureStage.State, entry.key, _ => store.remove(entry.key)), context)
    else ticked(store, entry, idle, context)
  }

  private def ticked(store: StateStore[K, S], entry: StoredState[K, S], idle: FiniteDuration, context: ElementContext): IO[Unit] =
    Ref.of[IO, Option[Step[S, R]]](None).flatMap { result =>
      val tick = processor.onTick(entry.state, idle, TickContext(shard, entry.key)).flatMap(step => result.set(Some(step)))
      recovery.attempted(FailedStep(FailureStage.Tick, entry.key, _ => tick), context) *>
        result.get.flatMap(_.traverse_(applied(store, entry.key, _, entry.key, context)))
    }

  private def idleFor(since: Instant, now: Instant): FiniteDuration = JavaDuration.between(since, now).toNanos.max(0L).nanos

  private def acknowledged(element: A, context: ElementContext): IO[Unit] =
    recovery.attempted(FailedStep(FailureStage.Acknowledge, element, processor.acknowledge(element, _)), context) *>
      shard.deliveries.settled(context.elementId)
}

/** Creating the work of a stateful processor. */
private[processing] object StatefulRun {

  /** The work of `processor` on `shard`. */
  def apply[A, K, S, R](
    processor:   StatefulProcessor[A, K, S, R],
    shard:       Shard,
    deadLetters: DeadLetterQueue,
    classifier:  ErrorClassifier
  ): StatefulRun[A, K, S, R] =
    StatefulRun(processor, shard, ElementRecovery.of(processor, shard, classifier, deadLetters))
}
