package dev.coilix.processing

import cats.effect.IO
import cats.syntax.all.*
import java.time.Instant
import munit.CatsEffectSuite

final class InMemoryDeadLetterQueueTest extends CatsEffectSuite {

  private def entry(processor: ProcessorId, elementId: String): DeadLetterEntry[Any] =
    DeadLetterEntry(
      processor,
      0,
      elementId,
      elementId.toUpperCase,
      FailureInfo(FailureStage.Process, "java.lang.IllegalArgumentException", "bad", "", Instant.EPOCH),
      1,
      1
    )

  test("lists the entries of a processor, newest first") {
    for {
      queue   <- InMemoryDeadLetterQueue.create()
      _       <- List("a", "b", "c").traverse_(id => queue.publish(entry(TestProcessor.Ticker, id)))
      _       <- queue.publish(entry(TestProcessor.Exporter, "x"))
      entries <- queue.list(TestProcessor.Ticker, 2)
    } yield assertEquals(entries.map(_.value), List("C", "B"))
  }

  test("keeps only the latest entries up to the capacity") {
    for {
      queue   <- InMemoryDeadLetterQueue.create(2)
      _       <- List("a", "b", "c").traverse_(id => queue.publish(entry(TestProcessor.Ticker, id)))
      entries <- queue.list(TestProcessor.Ticker, 10)
    } yield assertEquals(entries.map(_.elementId), List("c", "b"))
  }

  test("discards entries of a processor by element identifier") {
    for {
      queue   <- InMemoryDeadLetterQueue.create()
      _       <- List("a", "b").traverse_(id => queue.publish(entry(TestProcessor.Ticker, id)))
      _       <- queue.publish(entry(TestProcessor.Exporter, "a"))
      _       <- queue.discard(TestProcessor.Ticker, List("a"))
      ticker  <- queue.list(TestProcessor.Ticker, 10)
      exports <- queue.list(TestProcessor.Exporter, 10)
    } yield assertEquals((ticker.map(_.elementId), exports.map(_.elementId)), (List("b"), List("a")))
  }

  test("refuses a capacity below one") {
    InMemoryDeadLetterQueue.create(0).intercept[IllegalArgumentException].void
  }
}
