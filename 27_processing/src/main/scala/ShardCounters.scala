package dev.coilix.processing

import java.time.Instant

/**
 * What a shard has done since this replica took it over, kept across the restarts of its worker.
 *
 * @param received
 *   the elements that the flow of a [[dev.coilix.processing.StreamProcessor]] or a Kafka processor took from the source
 * @param processed
 *   the elements reported as processed, by the processor through [[dev.coilix.processing.ShardMetrics]] or, for a Kafka
 *   processor, by the offsets its flow emitted
 * @param lastProcessed
 *   when an element was last reported as processed
 * @param processingTime
 *   the steps measured with [[dev.coilix.processing.ShardMetrics.timed]]
 * @param retried
 *   the steps of elements repeated by [[dev.coilix.processing.FailureDecision.Retry]]
 * @param paused
 *   the pauses of the shard by [[dev.coilix.processing.FailureDecision.Pause]]
 * @param skipped
 *   the elements dropped by [[dev.coilix.processing.FailureDecision.Skip]]
 * @param deadLettered
 *   the elements sent to the [[dev.coilix.processing.DeadLetterQueue]]
 */
final case class ShardCounters(
  received:       Long,
  processed:      Long,
  lastProcessed:  Option[Instant],
  processingTime: ProcessingTime,
  retried:        Long = 0,
  paused:         Long = 0,
  skipped:        Long = 0,
  deadLettered:   Long = 0
)

/** The empty [[dev.coilix.processing.ShardCounters]]. */
object ShardCounters {

  /** Nothing done yet. */
  val none: ShardCounters = ShardCounters(0, 0, None, ProcessingTime.none)
}
