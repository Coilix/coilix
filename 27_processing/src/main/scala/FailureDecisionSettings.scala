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
  name:         String,
  attempts:     Int            = 3,
  backoff:      Backoff        = Backoff(),
  afterRetries: String         = "restart",
  pause:        FiniteDuration = 1.minute
) {

  /** The decision, or the problem with an unknown name. */
  def decision: Either[String, FailureDecision] =
    if (name == "retry") afterRetry.map(FailureDecision.Retry(backoff, attempts, _)) else simple(name)

  private def afterRetry: Either[String, FailureDecision] =
    simple(afterRetries).left.map(_ =>
      s"has unknown after-retries '$afterRetries', expected restart, stop, skip, dead-letter or pause"
    )

  private def simple(named: String): Either[String, FailureDecision] =
    named match {
      case "restart"     => Right(FailureDecision.Restart)
      case "stop"        => Right(FailureDecision.Stop)
      case "skip"        => Right(FailureDecision.Skip)
      case "dead-letter" => Right(FailureDecision.DeadLetter)
      case "pause"       => Right(FailureDecision.Pause(pause))
      case other         => Left(s"has unknown decision '$other', expected restart, stop, skip, dead-letter, pause or retry")
    }
}
