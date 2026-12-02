package dev.coilix.metrics

import cats.effect.IO
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.common.AttributesBuilder
import io.opentelemetry.api.metrics.Meter

/**
 * The [[dev.coilix.metrics.Metrics]] on an OpenTelemetry [[io.opentelemetry.api.metrics.Meter]]. The instruments record
 * synchronously and cheaply, so each method only suspends the call in `IO`.
 */
case class OpenTelemetryMetrics(meter: Meter) extends Metrics {

  override def counter(name: String, description: String, unit: String): MetricCounter = {
    val counter = meter.counterBuilder(name).setDescription(description).setUnit(unit).build()
    (amount, tags) => IO(counter.add(amount, OpenTelemetryMetrics.attributes(tags)))
  }

  override def gauge(name: String, description: String, unit: String): MetricGauge = {
    val gauge = meter.gaugeBuilder(name).setDescription(description).setUnit(unit).build()
    (value, tags) => IO(gauge.set(value, OpenTelemetryMetrics.attributes(tags)))
  }

  override def histogram(name: String, description: String, unit: String): MetricHistogram = {
    val histogram = meter.histogramBuilder(name).setDescription(description).setUnit(unit).build()
    (value, tags) => IO(histogram.record(value, OpenTelemetryMetrics.attributes(tags)))
  }
}

/** Turns tags into OpenTelemetry attributes. */
object OpenTelemetryMetrics {

  /** The name of the meter of Coilix. */
  val meterName: String = "dev.coilix"

  /** The attributes with the names and values of `tags`. */
  def attributes(tags: Seq[(String, String)]): Attributes =
    tags.foldLeft(Attributes.builder())((builder: AttributesBuilder, tag) => builder.put(tag._1, tag._2)).build()
}
