package dev.coilix.processing

import cats.effect.IO
import scala.concurrent.duration.FiniteDuration

/**
 * A processor that keeps a state per key, for example a session per vehicle, and changes it with every element.
 *
 * For each element Coilix reads the state of its [[dev.coilix.processing.StatefulProcessor.key]] from the
 * [[dev.coilix.processing.StateStore]] of the shard, or takes [[dev.coilix.processing.StatefulProcessor.initial]], runs
 * [[dev.coilix.processing.StatefulProcessor.step]], stores or removes the new state, emits the results with
 * [[dev.coilix.processing.StatefulProcessor.emit]] and only then acknowledges the element. A failure at any of these stages,
 * `Process`, `State`, `Emit` or `Acknowledge`, goes through [[dev.coilix.processing.ElementProcessor.failures]]; `Skip` of a
 * failed step acknowledges the element without changing the state. Elements with the same key are processed one after
 * another, up to [[dev.coilix.processing.StatefulProcessor.parallelism]] keys at once.
 *
 * With [[dev.coilix.processing.StatefulProcessor.tick]], every state of the shard is visited regularly: a state that
 * [[dev.coilix.processing.StatefulProcessor.retention]] finds removable is removed, and the others go through
 * [[dev.coilix.processing.StatefulProcessor.onTick]], which can close them. A tick runs while no element is processed. The
 * states are kept by an [[dev.coilix.processing.InMemoryStateStore]] by default, across restarts of the worker but not of the
 * application:
 *
 * ```scala
 * @Processor
 * final class VehicleSessions(feed: TelemetryFeed, sessions: SessionLog) extends StatefulProcessor[Telemetry, Vin, Session, Session] {
 *   override val id: AppProcessor = AppProcessor.VehicleSessions
 *
 *   override def source(shard: Shard): Stream[IO, Telemetry] = feed.telemetry(shard.slots)
 *
 *   override def key(telemetry: Telemetry): Vin = telemetry.vin
 *
 *   override def initial(vin: Vin): Session = Session.empty(vin)
 *
 *   override def step(session: Session, telemetry: Telemetry, context: ElementContext): IO[Step[Session, Session]] =
 *     IO.pure(Step.update(session.record(telemetry)))
 *
 *   override def tick: Option[FiniteDuration] = Some(1.minute)
 *
 *   override def onTick(session: Session, idle: FiniteDuration, context: TickContext[Vin]): IO[Step[Session, Session]] =
 *     IO.pure(if (idle > 5.minutes) Step.done(List(session)) else Step.keep(session))
 *
 *   override def emit(closed: List[Session], shard: Shard): IO[Unit] = sessions.saveAll(closed)
 * }
 * ```
 *
 * @tparam A
 *   the type of the elements
 * @tparam K
 *   the type of the keys, whose text must be stable, because it chooses the slot of the state
 * @tparam S
 *   the type of the states
 * @tparam R
 *   the type of the results
 */
trait StatefulProcessor[A, K, S, R] extends ElementProcessor[A] {

  /** The key of the state that the element changes. */
  def key(element: A): K

  /** The state of a key that has none yet. */
  def initial(key: K): S

  /** Changes the state of the key of the element; it runs again after a failure, so it must be idempotent. */
  def step(state: S, element: A, context: ElementContext): IO[Step[S, R]]

  /** Sends the results of a step or a tick on, after the state was stored. Nothing by default. */
  def emit(results: List[R], shard: Shard): IO[Unit] = IO.unit

  /** Tells the source that the element is done, after its state was stored and its results emitted. Nothing by default. */
  def acknowledge(element: A, context: ElementContext): IO[Unit] = IO.unit

  /**
   * The store of the states of the shard, opened for every start of its worker. By default the slots of the shard in an
   * [[dev.coilix.processing.InMemoryStateStore]] of this processor; an error stops the shard as `Failed`.
   */
  def store(shard: Shard): IO[StateStore[K, S]] = memory.opened(shard)

  /** How often the states of the shard are visited, never by default. */
  def tick: Option[FiniteDuration] = None

  /** The step of a tick for a state idle for `idle` since it was last stored; keeps the state by default. */
  def onTick(state: S, idle: FiniteDuration, context: TickContext[K]): IO[Step[S, R]] = IO.pure(Step.keep(state))

  /** Which states a tick removes without `onTick`, none by default. */
  def retention: StateRetention[S] = StateRetention.keepAll

  /** How many keys of the shard are processed at once, 1 by default. */
  def parallelism: Int = 1

  override def problems: List[String] =
    List(
      Option.when(parallelism < 1)(s"has parallelism $parallelism, at least 1 is needed"),
      tick.filter(_.length <= 0).map(interval => s"ticks every $interval, it must be positive")
    ).flatten

  private lazy val memory: InMemoryStateStore[K, S] = InMemoryStateStore.unsafe[K, S]()
}
