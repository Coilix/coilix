package dev.coilix.processing

import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * A [[dev.coilix.processing.FailureDecision]] in the configuration: `restart`, `stop`, `skip`, `dead-letter`, `pause` or
 * `retry`.
 *
 * ```yaml
 * { name: retry, attempts: 5, backoff: { initial: 200ms, max: 10s }, after-retries: pause, pause: 1m }
 * ```
 *
 * @param name
 *   the decision
 * @param attempts
 *   the retries of `retry`
 * @param backoff
 *   the delays of `retry`
 * @param afterRetries
 *   the decision after the last retry, any but `retry`
 * @param pause
 *   the duration of `pause`, also after the retries
 */
case class FailureDecisionSettings(
  name:         FailureDecisionKind,
  attempts:     Int                 = 3,
  backoff:      Backoff             = Backoff(),
  afterRetries: FailureDecisionKind = FailureDecisionKind.Restart,
  pause:        FiniteDuration      = 1.minute
) {

  /** The decision, or the problem with `after-retries = retry`. */
  def decision: Either[String, FailureDecision] =
    name match {
      case FailureDecisionKind.Retry => afterRetry.map(FailureDecision.Retry(backoff, attempts, _))
      case other                     => Right(simple(other))
    }

  private def afterRetry: Either[String, FailureDecision] =
    afterRetries match {
      case FailureDecisionKind.Retry => Left("has after-retries retry, expected restart, stop, skip, dead-letter or pause")
      case other                     => Right(simple(other))
    }

  private def simple(kind: FailureDecisionKind): FailureDecision =
    kind match {
      case FailureDecisionKind.Restart                           => FailureDecision.Restart
      case FailureDecisionKind.Stop                              => FailureDecision.Stop
      case FailureDecisionKind.Skip                              => FailureDecision.Skip
      case FailureDecisionKind.DeadLetter                        => FailureDecision.DeadLetter
      case FailureDecisionKind.Pause | FailureDecisionKind.Retry => FailureDecision.Pause(pause)
    }
}
