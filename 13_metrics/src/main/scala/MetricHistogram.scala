package dev.coilix.metrics

import cats.effect.IO
import scala.concurrent.duration.FiniteDuration

/** A histogram of measured values, which the export turns into buckets, a sum and a count. */
trait MetricHistogram {

  /** Records `value` in the series of `tags`. */
  def record(value: Double, tags: (String, String)*): IO[Unit]

  /** Records `duration` in seconds in the series of `tags`. */
  def recordDuration(duration: FiniteDuration, tags: (String, String)*): IO[Unit] =
    record(duration.toNanos.toDouble / 1e9, tags*)

  /** Runs `effect` and records how long it took in seconds, also when it fails or is cancelled. */
  def timed[A](effect: IO[A], tags: (String, String)*): IO[A] =
    IO.monotonic.flatMap(start => effect.guarantee(IO.monotonic.flatMap(end => recordDuration(end - start, tags*))))
}
