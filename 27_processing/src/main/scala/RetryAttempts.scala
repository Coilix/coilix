package dev.coilix.processing

import scala.concurrent.duration.FiniteDuration

/** A [[dev.coilix.processing.FailureDecision.Retry]] that still needs the decision taken when its attempts run out. */
case class RetryAttempts(backoff: Backoff, attempts: Int) {

  /** Takes `exhausted` after the last failed attempt. */
  def andThen(exhausted: FailureDecision): FailureDecision = FailureDecision.Retry(backoff, attempts, exhausted)

  /** Restarts the worker after the last failed attempt. */
  def thenRestart: FailureDecision = andThen(FailureDecision.Restart)

  /** Stops the shard as `Failed` after the last failed attempt. */
  def thenStop: FailureDecision = andThen(FailureDecision.Stop)

  /** Drops the element after the last failed attempt. */
  def thenSkip: FailureDecision = andThen(FailureDecision.Skip)

  /** Publishes the element to the dead letter queue after the last failed attempt. */
  def thenDeadLetter: FailureDecision = andThen(FailureDecision.DeadLetter)

  /** Pauses the shard for `duration` between further attempts after the last failed one. */
  def thenPause(duration: FiniteDuration): FailureDecision = andThen(FailureDecision.Pause(duration))
}
