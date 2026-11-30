package dev.coilix.processing

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.cluster.Member
import dev.coilix.processing.FailureDecision.*
import dev.coilix.processing.Journal.awaitUntil
import fs2.Stream
import java.time.Instant
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

final class StatefulProcessorTest extends CatsEffectSuite {

  private val replica = Member(0, "replica-0", None, Instant.EPOCH, "test")

  private val engine = ResourceFunFixture(
    Resource.eval(InMemoryDeadLetterQueue.create()).flatMap(queue => FiberEngine.resource(queue).map((_, queue)))
  )

  private def shard(slotCount: Int = 4): IO[Shard] = Shard.create(TestProcessor.Ticker, SlotSet(0, 1, slotCount), replica)

  private def recording(journal: Journal): WorkerEvents =
    new WorkerEvents {
      override def prepared: IO[Unit] = IO.unit

      override def finished: IO[Unit] = IO(journal.add("finished"))

      override def crashed(stage: FailureStage, error: Throwable): IO[Unit] =
        IO(journal.add(s"crashed in $stage: ${error.getMessage}"))

      override def halted(stage: FailureStage, error: Throwable): IO[Unit] =
        IO(journal.add(s"halted in $stage: ${error.getMessage}"))
    }

  /** Counts the readings of each vehicle and closes the count on `end`. */
  private class Counting(
    journal:  Journal,
    elements: Stream[IO, String],
    handling: FailureHandling                 = FailureHandling.default,
    states:   Option[StateStore[String, Int]] = None
  ) extends StatefulProcessor[String, String, Int, String] {
    override val id: ProcessorId = TestProcessor.Ticker

    override def source(shard: Shard): Stream[IO, String] = elements

    override def key(reading: String): String = reading.takeWhile(_ != ':')

    override def initial(vehicle: String): Int = 0

    override def step(count: Int, reading: String, context: ElementContext): IO[Step[Int, String]] =
      IO.raiseWhen(reading.endsWith(":bad"))(IllegalArgumentException(s"bad $reading")) *>
        IO.pure(if (reading.endsWith(":end")) Step.done(List(s"${key(reading)}=$count")) else Step.update(count + 1))

    override def emit(results: List[String], shard: Shard): IO[Unit] = IO(results.foreach(result => journal.add(s"emit $result")))

    override def acknowledge(reading: String, context: ElementContext): IO[Unit] = IO(journal.add(s"ack $reading"))

    override def store(shard: Shard): IO[StateStore[String, Int]] = states.fold(super.store(shard))(IO.pure)

    override def failures: FailureHandling = handling
  }

  private def ran(engine: FiberEngine, definition: ProcessorDefinition, journal: Journal, on: Shard): IO[Shard] =
    engine.start(definition, on, recording(journal)).as(on)

  private def polled(condition: IO[Boolean]): IO[Boolean] =
    condition.ifM(IO.pure(true), IO.sleep(5.millis) *> polled(condition)).timeoutTo(5.seconds, IO.pure(false))

  private def ended(journal: Journal): IO[Boolean] =
    awaitUntil(journal.all.exists(entry => entry == "finished" || entry.startsWith("crashed") || entry.startsWith("halted")))

  engine.test("keeps a state per key, emits after storing it and acknowledges each element after both") { (engine, _) =>
    val journal  = Journal()
    val counting = Counting(journal, Stream("car-1:a", "car-2:a", "car-1:b", "car-1:end"))
    for {
      on      <- shard()
      _       <- ran(engine, counting, journal, on)
      _       <- ended(journal)
      store   <- counting.store(on)
      entries <- store.entries
    } yield {
      assertEquals(
        journal.all,
        Vector("ack car-1:a", "ack car-2:a", "ack car-1:b", "emit car-1=2", "ack car-1:end", "finished")
      )
      assertEquals(entries.map(entry => (entry.key, entry.state)), List(("car-2", 1)))
    }
  }

  engine.test("keeps the states across restarts of the worker") { (engine, _) =>
    val journal  = Journal()
    val counting = Counting(journal, Stream("car-1:a"))
    for {
      first  <- shard()
      _      <- ran(engine, counting, journal, first)
      _      <- awaitUntil(journal.count("finished") == 1)
      second <- first.renewed
      _      <- ran(engine, counting, journal, second)
      _      <- awaitUntil(journal.count("finished") == 2)
      state  <- counting.store(second).flatMap(_.get("car-1"))
    } yield assertEquals(state, Some(2))
  }

  engine.test("acknowledges a skipped element without changing its state") { (engine, _) =>
    val journal  = Journal()
    val counting =
      Counting(journal, Stream("car-1:a", "car-1:bad", "car-1:end"), FailureHandling.on[IllegalArgumentException](Skip))
    for {
      on       <- shard()
      _        <- ran(engine, counting, journal, on)
      _        <- ended(journal)
      counters <- on.metrics.snapshot
    } yield {
      assertEquals(journal.all, Vector("ack car-1:a", "ack car-1:bad", "emit car-1=1", "ack car-1:end", "finished"))
      assertEquals((counters.processed, counters.skipped), (2L, 1L))
    }
  }

  engine.test("does not acknowledge an element whose state cannot be stored") { (engine, _) =>
    val journal  = Journal()
    val broken   = new StateStore[String, Int] {
      override def get(key: String): IO[Option[Int]] = IO.none

      override def put(key: String, state: Int): IO[Unit] = IO.raiseError(IllegalStateException("store offline"))

      override def remove(key: String): IO[Unit] = IO.unit

      override def entries: IO[List[StoredState[String, Int]]] = IO.pure(Nil)
    }
    val counting = Counting(journal, Stream("car-1:a"), states = Some(broken))
    shard().flatMap(ran(engine, counting, journal, _)) *> ended(journal).map { _ =>
      assertEquals(journal.all, Vector("crashed in State: store offline"))
    }
  }

  engine.test("stops the shard when the store has another number of slots") { (engine, _) =>
    val journal  = Journal()
    val counting = Counting(journal, Stream("car-1:a"))
    for {
      _ <- shard(4).flatMap(counting.store)
      _ <- shard(8).flatMap(ran(engine, counting, journal, _))
      _ <- ended(journal)
    } yield assert(journal.all.headOption.exists(_.startsWith("halted in State: The states of ticker have 4 slots")), journal.all)
  }

  engine.test("closes a state on a tick once onTick finds it complete") { (engine, _) =>
    val journal  = Journal()
    val sessions = new Counting(journal, Stream("car-2:a", "car-2:b") ++ Stream.never[IO]) {
      override def tick: Option[FiniteDuration] = Some(20.millis)

      override def onTick(count: Int, idle: FiniteDuration, context: TickContext[String]): IO[Step[Int, String]] =
        IO.pure(if (count >= 2) Step.done(List(s"${context.key} closed")) else Step.keep(count))
    }
    for {
      on      <- shard()
      _       <- ran(engine, sessions, journal, on)
      closed  <- awaitUntil(journal.contains("emit car-2 closed"))
      emptied <- polled(sessions.store(on).flatMap(_.entries).map(_.isEmpty))
    } yield {
      assert(closed, journal.all)
      assert(emptied)
    }
  }

  engine.test("removes on a tick the states the retention drops, without onTick") { (engine, _) =>
    val journal  = Journal()
    val sessions = new Counting(journal, Stream("car-1:a", "car-2:a") ++ Stream.never[IO]) {
      override def tick: Option[FiniteDuration] = Some(20.millis)

      override def onTick(count: Int, idle: FiniteDuration, context: TickContext[String]): IO[Step[Int, String]] =
        IO(journal.add(s"tick ${context.key}")).as(Step.keep(count))

      override def retention: StateRetention[Int] = StateRetention((_, _) => true)
    }
    for {
      on      <- shard()
      _       <- ran(engine, sessions, journal, on)
      acked   <- awaitUntil(journal.contains("ack car-2:a"))
      emptied <- polled(sessions.store(on).flatMap(_.entries).map(_.isEmpty))
    } yield {
      assert(acked && emptied, journal.all)
      assertEquals(journal.startingWith("tick"), Vector.empty)
    }
  }
}
