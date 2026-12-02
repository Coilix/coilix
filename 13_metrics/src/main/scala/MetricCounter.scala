package dev.coilix.metrics

import cats.effect.IO

/** A counter that only grows. Create it once, for example in a field, and record through it many times. */
trait MetricCounter {

  /** Adds `amount`, which must not be negative, to the series of `tags`. */
  def add(amount: Long, tags: (String, String)*): IO[Unit]

  /** Adds one to the series of `tags`. */
  def increment(tags: (String, String)*): IO[Unit] =
    add(1L, tags*)
}
