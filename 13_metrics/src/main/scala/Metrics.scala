package dev.coilix.metrics

import io.opentelemetry.api.OpenTelemetry

/**
 * Creates the instruments that record the metrics of the application and of Coilix.
 *
 * The bean `metrics` records through the OpenTelemetry API. Without an OpenTelemetry SDK, such as the one of the
 * `coilix-opentelemetry` module, the instruments record nothing and cost almost nothing, so code records its metrics
 * whether or not the application exports them.
 *
 * ```scala
 * @Service
 * case class Orders(metrics: Metrics) {
 *   private val placed = metrics.counter("shop_orders_placed_total", "Orders placed")
 *
 *   def place(order: Order): IO[Unit] = save(order) *> placed.increment("channel" -> order.channel)
 * }
 * ```
 *
 * Names follow the Prometheus style, in snake case with the unit and `_total` for counters. Tags are pairs of a name and a
 * value; keep their values to a small set, because each combination is a separate series.
 */
trait Metrics {

  /** A counter that only grows, such as the number of handled requests. */
  def counter(name: String, description: String = "", unit: String = ""): MetricCounter

  /** A gauge that holds the last value set, such as the number of open connections. */
  def gauge(name: String, description: String = "", unit: String = ""): MetricGauge

  /** A histogram of measured values, such as the duration of requests in seconds. */
  def histogram(name: String, description: String = "", unit: String = ""): MetricHistogram
}

/** The metrics that record nothing. */
object Metrics {

  /** Instruments that record nothing, for code that runs without the metrics module. */
  val noop: Metrics = OpenTelemetryMetrics(OpenTelemetry.noop().getMeter(OpenTelemetryMetrics.meterName))
}
