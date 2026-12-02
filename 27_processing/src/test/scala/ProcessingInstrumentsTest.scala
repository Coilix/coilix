package dev.coilix.processing

import cats.effect.IO
import dev.coilix.metrics.MetricCounter
import dev.coilix.metrics.MetricGauge
import dev.coilix.metrics.MetricHistogram
import dev.coilix.metrics.Metrics
import java.util.concurrent.atomic.AtomicReference
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class ProcessingInstrumentsTest extends CatsEffectSuite {

  private object InvoiceExport extends ProcessorId

  private case class Recorded(lines: AtomicReference[List[String]]) extends Metrics {

    override def counter(name: String, description: String, unit: String): MetricCounter =
      (amount, tags) => remembered(s"$name ${tagsOf(tags)} $amount")

    override def gauge(name: String, description: String, unit: String): MetricGauge =
      (_, _) => IO.unit

    override def histogram(name: String, description: String, unit: String): MetricHistogram =
      (_, tags) => remembered(s"$name ${tagsOf(tags)}")

    private def remembered(line: String): IO[Unit] =
      IO { val _ = lines.updateAndGet(_ :+ line) }

    private def tagsOf(tags: Seq[(String, String)]): String =
      tags.map((key, value) => s"$key=$value").mkString(",")
  }

  test("exports the counters of a shard with the name of its processor and its index") {
    val recorded    = Recorded(AtomicReference(Nil))
    val instruments = ProcessingInstruments(recorded)
    for {
      metrics <- ShardMetrics.create(InvoiceExport, 2, instruments)
      _       <- metrics.recordReceived(3) *> metrics.timed(IO.sleep(1.milli), count = 2) *> metrics.recordRetried
      _       <- metrics.recordPaused *> metrics.recordSkipped *> metrics.recordDeadLettered
    } yield assertEquals(
      recorded.lines.get,
      List(
        "coilix_processing_received_total processor=invoice-export,shard=2 3",
        "coilix_processing_processed_total processor=invoice-export,shard=2 2",
        "coilix_processing_step_duration_seconds processor=invoice-export,shard=2",
        "coilix_processing_retried_total processor=invoice-export,shard=2 1",
        "coilix_processing_paused_total processor=invoice-export,shard=2 1",
        "coilix_processing_skipped_total processor=invoice-export,shard=2 1",
        "coilix_processing_dead_lettered_total processor=invoice-export,shard=2 1"
      )
    )
  }
}
