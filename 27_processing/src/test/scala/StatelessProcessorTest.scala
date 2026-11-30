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

final class StatelessProcessorTest extends CatsEffectSuite {

  private val replica = Member(0, "replica-0", None, Instant.EPOCH, "test")

  private val quickly = Backoff.fixed(1.milli)

  private val engine = ResourceFunFixture(
    Resource.eval(InMemoryDeadLetterQueue.create()).flatMap(queue => FiberEngine.resource(queue).map((_, queue)))
  )

  private def shard: IO[Shard] = Shard.create(TestProcessor.Ticker, SlotSet(0, 1, 4), replica)

  private def recording(journal: Journal): WorkerEvents =
    new WorkerEvents {
      override def prepared: IO[Unit] = IO.unit

      override def finished: IO[Unit] = IO(journal.add("finished"))

      override def crashed(stage: FailureStage, error: Throwable): IO[Unit] =
        IO(journal.add(s"crashed in $stage: ${error.getMessage}"))

      override def halted(stage: FailureStage, error: Throwable): IO[Unit] =
        IO(journal.add(s"halted in $stage: ${error.getMessage}"))
    }

  private def processor(
    journal:  Journal,
    elements: Stream[IO, String],
    handling: FailureHandling                     = FailureHandling.default,
    failing:  (String, ElementContext) => Boolean = (_, _) => false,
    ackFails: String => Boolean                   = _ => false
  ): StatelessProcessor[String] =
    new StatelessProcessor[String] {
      override val id: ProcessorId = TestProcessor.Ticker

      override def source(shard: Shard): Stream[IO, String] = elements

      override def process(element: String, context: ElementContext): IO[Unit] =
        IO(journal.add(s"process $element ${context.delivery}/${context.attempt}")) *>
          IO.raiseWhen(failing(element, context))(IllegalArgumentException(s"bad $element"))

      override def acknowledge(element: String, context: ElementContext): IO[Unit] =
        IO.raiseWhen(ackFails(element))(IllegalStateException(s"no commit for $element")) *> IO(journal.add(s"ack $element"))

      override def failures: FailureHandling = handling
    }

  private def ran(engine: FiberEngine, definition: StatelessProcessor[String], journal: Journal): IO[Shard] =
    shard.flatMap(ranOn(engine, definition, journal, _))

  private def ranOn(engine: FiberEngine, definition: StatelessProcessor[String], journal: Journal, on: Shard): IO[Shard] =
    engine.start(definition, on, recording(journal)).as(on)

  private def ended(journal: Journal): IO[Boolean] =
    awaitUntil(journal.all.exists(entry => entry == "finished" || entry.startsWith("crashed") || entry.startsWith("halted")))

  engine.test("processes and acknowledges every element in order") { (engine, _) =>
    val journal = Journal()
    for {
      shard    <- ran(engine, processor(journal, Stream("a", "b")), journal)
      done     <- ended(journal)
      counters <- shard.metrics.snapshot
      pending  <- shard.deliveries.size
    } yield {
      assert(done, journal.all)
      assertEquals(journal.all, Vector("process a 1/1", "ack a", "process b 1/1", "ack b", "finished"))
      assertEquals((counters.received, counters.processed, pending), (2L, 2L, 0))
    }
  }

  engine.test("processes elements in parallel and acknowledges them in the order of the source") { (engine, _) =>
    val journal  = Journal()
    val parallel = new StatelessProcessor[String] {
      override val id: ProcessorId = TestProcessor.Ticker

      override def source(shard: Shard): Stream[IO, String] = Stream("slow", "fast")

      override def process(element: String, context: ElementContext): IO[Unit] =
        IO.sleep(if (element == "slow") 100.millis else 1.milli) *> IO(journal.add(s"process $element"))

      override def acknowledge(element: String, context: ElementContext): IO[Unit] = IO(journal.add(s"ack $element"))

      override def concurrency: Concurrency[String] = Concurrency.parallel(2)
    }
    ran(engine, parallel, journal) *> ended(journal).map { _ =>
      assertEquals(journal.all, Vector("process fast", "process slow", "ack slow", "ack fast", "finished"))
    }
  }

  engine.test("holds the source of a paused shard and reads it again when it is resumed") { (engine, _) =>
    val journal = Journal()
    for {
      on      <- shard
      _       <- on.pauseSignal.set(true)
      _       <- engine.start(processor(journal, Stream("a")), on, recording(journal))
      held    <- awaitUntil(journal.contains("process a 1/1"), 100.millis)
      _       <- on.pauseSignal.set(false)
      resumed <- awaitUntil(journal.contains("process a 1/1"))
    } yield assert(!held && resumed, journal.all)
  }

  engine.test("retries a failed element in the worker until it succeeds") { (engine, _) =>
    val journal = Journal()
    val flaky   = processor(
      journal,
      Stream("a"),
      FailureHandling.on[IllegalArgumentException](retry(quickly).upTo(3).thenStop),
      (_, context) => context.attempt < 3
    )
    for {
      shard    <- ran(engine, flaky, journal)
      _        <- ended(journal)
      counters <- shard.metrics.snapshot
    } yield {
      assertEquals(journal.all, Vector("process a 1/1", "process a 1/2", "process a 1/3", "ack a", "finished"))
      assertEquals((counters.retried, counters.processed), (2L, 1L))
    }
  }

  engine.test("takes the next decision when the retries run out") { (engine, _) =>
    val journal = Journal()
    val broken  = processor(journal, Stream("a", "b"), FailureHandling.otherwise(retry(quickly).upTo(2).thenRestart), (_, _) => true)
    for {
      shard    <- ran(engine, broken, journal)
      _        <- ended(journal)
      counters <- shard.metrics.snapshot
      pending  <- shard.deliveries.size
    } yield {
      assertEquals(journal.all, Vector("process a 1/1", "process a 1/2", "process a 1/3", "crashed in Process: bad a"))
      assertEquals((counters.retried, counters.processed, pending), (2L, 0L, 1))
    }
  }

  engine.test("skips an element, acknowledges it and goes on") { (engine, _) =>
    val journal = Journal()
    val picky   =
      processor(journal, Stream("a", "b"), FailureHandling.on[IllegalArgumentException](Skip), (element, _) => element == "a")
    for {
      shard    <- ran(engine, picky, journal)
      _        <- ended(journal)
      counters <- shard.metrics.snapshot
    } yield {
      assertEquals(journal.all, Vector("process a 1/1", "ack a", "process b 1/1", "ack b", "finished"))
      assertEquals((counters.skipped, counters.processed), (1L, 1L))
    }
  }

  engine.test("sends an element to dead letters with its failure and acknowledges it") { (engine, queue) =>
    val journal = Journal()
    val picky   = processor(
      journal,
      Stream("a", "b"),
      FailureHandling.on[IllegalArgumentException](retry(quickly).upTo(1).thenDeadLetter),
      (element, _) => element == "a"
    )
    for {
      shard    <- ran(engine, picky, journal)
      _        <- ended(journal)
      counters <- shard.metrics.snapshot
      letters  <- queue.list(TestProcessor.Ticker, 10)
    } yield {
      assertEquals(journal.all.last, "finished")
      assert(journal.contains("ack a"), journal.all)
      assertEquals(counters.deadLettered, 1L)
      assertEquals(
        letters.map(letter => (letter.elementId, letter.value, letter.failure.message, letter.attempts, letter.deliveries)),
        List(("a", "a", "bad a", 2, 1))
      )
    }
  }

  engine.test("restarts instead of losing an element whose dead letter fails") { (_, _) =>
    val journal = Journal()
    val failing = new DeadLetterQueue {
      override def publish(entry: DeadLetterEntry[Any]): IO[Unit] = IO.raiseError(IllegalStateException("queue offline"))
    }
    val picky   = processor(journal, Stream("a"), FailureHandling.otherwise(DeadLetter), (_, _) => true)
    FiberEngine.resource(failing).use { engine =>
      ran(engine, picky, journal) *> ended(journal).map { _ =>
        assertEquals(journal.all, Vector("process a 1/1", "crashed in Process: queue offline"))
      }
    }
  }

  engine.test("stops the shard without a restart on Stop") { (engine, _) =>
    val journal = Journal()
    val strict  = processor(journal, Stream("a", "b"), FailureHandling.otherwise(Stop), (_, _) => true)
    ran(engine, strict, journal) *> ended(journal).map { _ =>
      assertEquals(journal.all, Vector("process a 1/1", "halted in Process: bad a"))
    }
  }

  engine.test("pauses the shard and repeats the element until it succeeds") { (engine, _) =>
    val journal = Journal()
    val patient = processor(
      journal,
      Stream("a"),
      FailureHandling.otherwise(Pause(5.millis)),
      (_, context) => context.attempt < 3
    )
    for {
      shard    <- ran(engine, patient, journal)
      _        <- ended(journal)
      counters <- shard.metrics.snapshot
    } yield {
      assertEquals(journal.all, Vector("process a 1/1", "process a 1/2", "process a 1/3", "ack a", "finished"))
      assertEquals(counters.paused, 2L)
    }
  }

  engine.test("ends a pause when the shard stops, without acknowledging the element") { (engine, _) =>
    val journal = Journal()
    val patient = processor(journal, Stream("a") ++ Stream.never[IO], FailureHandling.otherwise(Pause(1.minute)), (_, _) => true)
    for {
      on      <- shard
      worker  <- engine.start(patient, on, recording(journal))
      _       <- awaitUntil(journal.contains("process a 1/1"))
      outcome <- worker.stop(5.seconds)
      _       <- ended(journal)
      pending <- on.deliveries.size
    } yield {
      assertEquals(outcome, StopOutcome.Stopped)
      assertEquals(journal.all, Vector("process a 1/1", "finished"))
      assertEquals(pending, 1)
    }
  }

  engine.test("restarts on a failed acknowledgement even with a rule that skips elements") { (engine, _) =>
    val journal = Journal()
    val picky   = processor(journal, Stream("a"), FailureHandling.on[IllegalStateException](Skip), ackFails = _ == "a")
    ran(engine, picky, journal) *> ended(journal).map { _ =>
      assertEquals(journal.all, Vector("process a 1/1", "crashed in Acknowledge: no commit for a"))
    }
  }

  engine.test("counts deliveries across restarts and sends a poison element to dead letters") { (engine, queue) =>
    val journal = Journal()
    val poison  = processor(
      journal,
      Stream("a", "b"),
      FailureHandling.poisonAfter(2)(DeadLetter),
      (element, _) => element == "a"
    )
    for {
      first   <- shard
      _       <- ranOn(engine, poison, journal, first)
      _       <- awaitUntil(journal.contains("crashed in Process: bad a"))
      second  <- first.renewed
      _       <- ranOn(engine, poison, journal, second)
      _       <- awaitUntil(journal.contains("finished"))
      letters <- queue.list(TestProcessor.Ticker, 10)
    } yield {
      assertEquals(
        journal.all,
        Vector("process a 1/1", "crashed in Process: bad a", "process a 2/1", "ack a", "process b 1/1", "ack b", "finished")
      )
      assertEquals(letters.map(letter => (letter.elementId, letter.deliveries)), List(("a", 2)))
    }
  }
}
