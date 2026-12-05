package dev.coilix.cqrs

import dev.coilix.metrics.MetricCounter
import dev.coilix.metrics.MetricHistogram
import dev.coilix.metrics.Metrics

/**
 * The metrics of the command line, tagged with the name of the command.
 *
 * @param commands
 *   runs of commands, also tagged with the `result`: `ok`, `rejected` for an error of the application or `failed` for an
 *   unexpected failure
 * @param duration
 *   the durations of the runs, with the same tags
 * @param conflicts
 *   saves rejected because another command saved the state first
 * @param effectsFailures
 *   effects that failed after the state was saved and that the application did not recover
 */
case class CqrsInstruments(
  commands:        MetricCounter,
  duration:        MetricHistogram,
  conflicts:       MetricCounter,
  effectsFailures: MetricCounter
)

/** Creates the instruments. */
object CqrsInstruments {

  /** The instruments recorded by `metrics`. */
  def apply(metrics: Metrics): CqrsInstruments =
    CqrsInstruments(
      metrics.counter("coilix_cqrs_commands_total", "Commands run by the command line"),
      metrics.histogram("coilix_cqrs_command_duration_seconds", "Durations of the commands run by the command line", "s"),
      metrics.counter("coilix_cqrs_conflicts_total", "Saves rejected because another command saved the state first"),
      metrics.counter("coilix_cqrs_effects_failures_total", "Effects that failed after the state was saved")
    )

  /** Instruments that record nothing. */
  val noop: CqrsInstruments = CqrsInstruments(Metrics.noop)
}
