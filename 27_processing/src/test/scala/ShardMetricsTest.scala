package dev.coilix.processing

import cats.effect.IO
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class ShardMetricsTest extends CatsEffectSuite {

  test("counts received and processed elements and remembers when it last processed one") {
    for {
      metrics  <- ShardMetrics.create
      _        <- metrics.recordReceived(5) *> metrics.recordReceived(2) *> metrics.recordProcessed(4)
      counters <- metrics.snapshot
    } yield assertEquals((counters.received, counters.processed, counters.lastProcessed.isDefined), (7L, 4L, true))
  }

  test("measures timed steps and counts their elements only when they succeed") {
    for {
      metrics  <- ShardMetrics.create
      _        <- metrics.timed(IO.sleep(20.millis), count = 3)
      failed   <- metrics.timed(IO.raiseError[Unit](IllegalStateException("the printer jammed")), count = 2).attempt
      counters <- metrics.snapshot
    } yield {
      assert(failed.isLeft)
      assertEquals((counters.processed, counters.processingTime.count), (3L, 1L))
      assert(counters.processingTime.max >= 20.millis, counters.processingTime.toString)
    }
  }

  test("keeps the longest step and gives the mean time") {
    val time = ProcessingTime.none.adding(10.millis).adding(30.millis).adding(20.millis)
    assertEquals((time.count, time.total, time.max, time.mean), (3L, 60.millis, 30.millis, Some(20.millis)))
    assertEquals(ProcessingTime.none.mean, None)
  }
}
