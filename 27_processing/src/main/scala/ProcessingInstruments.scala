package dev.coilix.processing

import dev.coilix.metrics.MetricCounter
import dev.coilix.metrics.MetricHistogram
import dev.coilix.metrics.Metrics

/**
 * The instruments that export the counters of every shard, tagged with `processor` and `shard`:
 * `coilix_processing_received_total`, `coilix_processing_processed_total`, `coilix_processing_retried_total`,
 * `coilix_processing_paused_total`, `coilix_processing_skipped_total`, `coilix_processing_dead_lettered_total` and the
 * histogram `coilix_processing_step_duration_seconds` of the steps timed by [[dev.coilix.processing.ShardMetrics.timed]].
 */
case class ProcessingInstruments(
  received:     MetricCounter,
  processed:    MetricCounter,
  retried:      MetricCounter,
  paused:       MetricCounter,
  skipped:      MetricCounter,
  deadLettered: MetricCounter,
  steps:        MetricHistogram
)

/** Creates the instruments. */
object ProcessingInstruments {

  /** The instruments on `metrics`. */
  def apply(metrics: Metrics): ProcessingInstruments =
    ProcessingInstruments(
      metrics.counter("coilix_processing_received_total", "Elements taken from the source by a shard"),
      metrics.counter("coilix_processing_processed_total", "Elements processed by a shard"),
      metrics.counter("coilix_processing_retried_total", "Steps of elements repeated by a retry"),
      metrics.counter("coilix_processing_paused_total", "Pauses of a shard after a failed element"),
      metrics.counter("coilix_processing_skipped_total", "Failed elements dropped by a shard"),
      metrics.counter("coilix_processing_dead_lettered_total", "Failed elements sent to the dead letter queue"),
      metrics.histogram("coilix_processing_step_duration_seconds", "Durations of the timed steps of a shard", "s")
    )

  /** Instruments that record nothing. */
  val noop: ProcessingInstruments = ProcessingInstruments(Metrics.noop)
}
