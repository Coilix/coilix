package dev.coilix.processing

import scala.concurrent.duration.Duration
import scala.concurrent.duration.FiniteDuration

/**
 * How long the measured steps of a shard took: how many there were, their total and the longest one.
 *
 * @param count
 *   the number of measured steps
 * @param total
 *   the time of all of them
 * @param max
 *   the longest step
 */
final case class ProcessingTime(count: Long, total: FiniteDuration, max: FiniteDuration) {

  /** The mean time of a step, or `None` before the first one. */
  def mean: Option[FiniteDuration] = Option.when(count > 0)(total / count)

  /** These times with one more step that took `took`. */
  def adding(took: FiniteDuration): ProcessingTime =
    ProcessingTime(count + 1, total + took, if (took > max) took else max)
}

/** The empty [[dev.coilix.processing.ProcessingTime]]. */
object ProcessingTime {

  /** No measured step yet. */
  val none: ProcessingTime = ProcessingTime(0, Duration.Zero, Duration.Zero)
}
