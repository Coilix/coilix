package dev.coilix.metrics

import cats.effect.IO

/** A gauge that holds the last value set for each series. */
trait MetricGauge {

  /** Sets the value of the series of `tags`. */
  def set(value: Double, tags: (String, String)*): IO[Unit]
}
