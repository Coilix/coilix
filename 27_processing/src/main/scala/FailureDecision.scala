package dev.coilix.processing

import scala.concurrent.duration.FiniteDuration

/**
 * What a [[dev.coilix.processing.StatelessProcessor]] does with an element whose step failed, chosen by its
 * [[dev.coilix.processing.FailureHandling]].
 *
 * ```scala
 * import dev.coilix.processing.FailureDecision.*
 *
 * FailureHandling
 *   .on[SocketTimeoutException](retry(Backoff.exponential(200.millis, 10.seconds)).upTo(5).thenPause(1.minute))
 *   .on[MalformedInputException](Skip)
 *   .otherwise(Restart)
 * ```
 */
enum FailureDecision {

  /**
   * Repeats the failed step in the worker, without a restart, after a delay from `backoff`, at most `attempts` times, and then
   * takes `exhausted`. Built with [[dev.coilix.processing.FailureDecision.retry]].
   */
  case Retry(backoff: Backoff, attempts: Int, exhausted: FailureDecision)

  /** Drops the element: acknowledges it without effect, counts it as skipped and logs it. */
  case Skip

  /**
   * Publishes the element to the [[dev.coilix.processing.DeadLetterQueue]] and acknowledges it. When the publication fails,
   * the worker restarts, so the element is never lost.
   */
  case DeadLetter

  /**
   * Holds the shard for the duration and repeats the step, until it succeeds or the shard stops, without a restart, for
   * example while a database is offline. The source takes nothing new meanwhile.
   */
  case Pause(duration: FiniteDuration)

  /** Restarts the worker under the restart policy of the processor; the element was not acknowledged, so it comes back. */
  case Restart

  /** The shard becomes `Failed` at once, without a restart, and waits to be started through the manager. */
  case Stop

  /** Whether this decision can end with the element dropped, which only the `Process` stage allows. */
  def dropsElement: Boolean =
    this match {
      case Skip | DeadLetter      => true
      case Retry(_, _, exhausted) => exhausted.dropsElement
      case _                      => false
    }

  /** The reason why this decision is invalid, if it is. */
  def problem: Option[String] =
    this match {
      case Retry(_, attempts, _) if attempts < 1   => Some(s"retries $attempts times, at least 1 is needed")
      case Retry(_, _, exhausted)                  => exhausted.problem
      case Pause(duration) if duration.length <= 0 => Some(s"pauses for $duration, it must be positive")
      case _                                       => None
    }
}

/** Building a [[dev.coilix.processing.FailureDecision.Retry]]. */
object FailureDecision {

  /** A retry with delays from `backoff`; its number of attempts comes next, with `upTo`. */
  def retry(backoff: Backoff): RetryBackoff = RetryBackoff(backoff)
}
