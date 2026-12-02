package dev.coilix.web
package metered

import cats.effect.IO
import dev.coilix.metrics.MetricCounter
import dev.coilix.metrics.MetricGauge
import dev.coilix.metrics.MetricHistogram
import dev.coilix.metrics.Metrics
import dev.coilix.metrics.MetricsExposition
import java.util.concurrent.atomic.AtomicReference

/** Keeps the recorded values of histograms and shows them, one line for each, as the exposition of the management server. */
case class RecordedMetrics(lines: AtomicReference[List[String]]) extends Metrics with MetricsExposition {

  override def counter(name: String, description: String, unit: String): MetricCounter =
    (_, _) => IO.unit

  override def gauge(name: String, description: String, unit: String): MetricGauge =
    (_, _) => IO.unit

  override def histogram(name: String, description: String, unit: String): MetricHistogram =
    (_, tags) => IO { val _ = lines.updateAndGet(_ :+ s"$name${tags.map((key, value) => s"$key=$value").mkString("{", ",", "}")}") }

  override def contentType: String = "text/plain; charset=utf-8"

  override def render: IO[String] = IO(lines.get.mkString("\n"))
}
