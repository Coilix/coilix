package dev.coilix.processing

import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * How a [[dev.coilix.processing.BatchProcessor]] groups the elements of its source: a batch is complete when it has `maxSize`
 * elements or when `maxWait` has passed since its first element.
 */
case class Batching(maxSize: Int = 500, maxWait: FiniteDuration = 1.second) {

  /** The reasons why these batches are invalid, empty when they are valid. */
  def problems: List[String] =
    List(
      Option.when(maxSize < 1)(s"has batches of at most $maxSize elements, at least 1 is needed"),
      Option.when(maxWait.length <= 0)(s"waits $maxWait for a batch, it must be positive")
    ).flatten
}
