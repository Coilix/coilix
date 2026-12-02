package dev.coilix.opentelemetry

import cats.effect.IO
import dev.coilix.metrics.MetricsExposition

/** The metrics collected by `reader` in the Prometheus text format, which the `web` module serves at `GET /metrics`. */
case class PrometheusExposition(reader: CollectingMetricReader) extends MetricsExposition {

  override def contentType: String = PrometheusText.contentType

  override def render: IO[String] = IO(PrometheusText.render(reader.collect))
}
