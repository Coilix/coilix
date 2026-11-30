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

final class BatchProcessorTest extends CatsEffectSuite {

  private val replica = Member(0, "replica-0", None, Instant.EPOCH, "test")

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
    elements: List[String],
    handling: FailureHandling = FailureHandling.default,
    size:     Int             = 2
  )(result: (List[String], BatchContext) => IO[BatchResult[String]]): BatchProcessor[String] =
    new BatchProcessor[String] {
      override val id: ProcessorId = TestProcessor.Ticker

      override def source(shard: Shard): Stream[IO, String] = Stream.emits(elements)

      override def batching: Batching = Batching(size, 1.second)

      override def process(batch: List[String], context: BatchContext): IO[BatchResult[String]] =
        IO(journal.add(s"process ${batch.mkString(",")} ${context.attempt}")) *> result(batch, context)

      override def acknowledge(batch: List[String], context: BatchContext): IO[Unit] =
        IO(journal.add(s"ack ${batch.mkString(",")}"))

      override def failures: FailureHandling = handling
    }

  private def ran(engine: FiberEngine, definition: BatchProcessor[String], journal: Journal): IO[Shard] =
    shard.flatMap(on => engine.start(definition, on, recording(journal)).as(on))

  private def ended(journal: Journal): IO[Boolean] =
    awaitUntil(journal.all.exists(entry => entry == "finished" || entry.startsWith("crashed") || entry.startsWith("halted")))

  engine.test("processes and acknowledges the elements in batches of the configured size") { (engine, _) =>
    val journal = Journal()
    for {
      shard    <- ran(engine, processor(journal, List("a", "b", "c"))((_, _) => IO.pure(BatchResult.succeeded)), journal)
      _        <- ended(journal)
      counters <- shard.metrics.snapshot
      pending  <- shard.deliveries.size
    } yield {
      assertEquals(journal.all, Vector("process a,b 1", "ack a,b", "process c 1", "ack c", "finished"))
      assertEquals((counters.processed, counters.processingTime.count, pending), (3L, 2L, 0))
    }
  }

  engine.test("retries a failed element of a batch alone and then acknowledges the batch") { (engine, _) =>
    val journal = Journal()
    val partial = processor(journal, List("a", "b"), FailureHandling.otherwise(retry(Backoff.fixed(1.milli)).upTo(2).thenStop)) {
      (batch, context) =>
        IO.pure(if (batch.contains("b") && context.attempt < 2) BatchResult.failed("b" -> IllegalStateException("busy"))
        else BatchResult.succeeded)
    }
    for {
      shard    <- ran(engine, partial, journal)
      _        <- ended(journal)
      counters <- shard.metrics.snapshot
    } yield {
      assertEquals(journal.all, Vector("process a,b 1", "process b 2", "ack a,b", "finished"))
      assertEquals((counters.processed, counters.retried), (2L, 1L))
    }
  }

  engine.test("sends the rejected elements of a batch to dead letters and acknowledges the rest") { (engine, queue) =>
    val journal = Journal()
    val picky   = processor(journal, List("a", "b", "c"), FailureHandling.otherwise(DeadLetter), size = 3) { (batch, _) =>
      IO.pure(BatchResult(batch.filter(_ != "b").map(_ -> IllegalArgumentException("rejected"))))
    }
    for {
      shard    <- ran(engine, picky, journal)
      _        <- ended(journal)
      counters <- shard.metrics.snapshot
      letters  <- queue.list(TestProcessor.Ticker, 10)
    } yield {
      assertEquals(journal.all, Vector("process a,b,c 1", "ack a,b,c", "finished"))
      assertEquals((counters.processed, counters.deadLettered), (1L, 2L))
      assertEquals(letters.map(_.elementId), List("c", "a"))
    }
  }

  engine.test("handles every element of a batch that fails as a whole") { (engine, _) =>
    val journal = Journal()
    val broken  = processor(journal, List("a", "b"), FailureHandling.otherwise(Skip)) { (_, _) =>
      IO.raiseError(IllegalStateException("index offline"))
    }
    for {
      shard    <- ran(engine, broken, journal)
      _        <- ended(journal)
      counters <- shard.metrics.snapshot
    } yield {
      assertEquals(journal.all, Vector("process a,b 1", "ack a,b", "finished"))
      assertEquals((counters.processed, counters.skipped), (0L, 2L))
    }
  }

  engine.test("restarts without acknowledging a batch whose element cannot be processed") { (engine, _) =>
    val journal = Journal()
    val broken  = processor(journal, List("a", "b")) { (batch, _) =>
      IO.pure(BatchResult.failed("a" -> IllegalStateException("bad a")))
    }
    ran(engine, broken, journal) *> ended(journal).map { _ =>
      assertEquals(journal.all, Vector("process a,b 1", "crashed in Process: bad a"))
    }
  }

  test("reports batches without elements or time") {
    assertEquals(
      Batching(0, 0.seconds).problems,
      List("has batches of at most 0 elements, at least 1 is needed", "waits 0 seconds for a batch, it must be positive")
    )
  }
}
