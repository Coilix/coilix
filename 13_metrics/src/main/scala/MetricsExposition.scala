package dev.coilix.metrics

import cats.effect.IO

/**
 * The current metrics as a text that a monitoring system reads, such as the Prometheus text format. The `web` module serves
 * the bean of this type at `GET /metrics` of the management server; the `coilix-opentelemetry` module provides one.
 */
trait MetricsExposition {

  /** The media type of the text, with its version and character set. */
  def contentType: String

  /** The text with the values of all metrics at this moment. */
  def render: IO[String]
}
