package dev.coilix.cqrs

import dev.coilix.concurrency.RetryPolicy
import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * How the command line retries a command whose state another command saved in the meantime: it loads the state again and runs
 * the command once more, because nothing before the saving has effects.
 *
 * The defaults come from `coilix.cqrs.conflict-retry`; a caller passes its own to the command bus, and a command can override
 * both with [[dev.coilix.cqrs.CqrsCommand.conflictRetry]].
 *
 * @param maxAttempts
 *   the number of tries including the first one
 * @param initialDelay
 *   the wait before the second try
 * @param maxDelay
 *   the upper limit of every wait
 * @param jitter
 *   the part of a wait by which it is spread randomly, so that the same commands do not collide again
 * @param maxTime
 *   the longest time of all tries together; no try starts after it, so a caller waiting for an answer is not held long
 */
case class ConflictRetry(
  maxAttempts:  Int            = 3,
  initialDelay: FiniteDuration = 20.millis,
  maxDelay:     FiniteDuration = 50.millis,
  jitter:       Double         = 0.5,
  maxTime:      FiniteDuration = 500.millis
) {

  /** The waits between the tries as a [[dev.coilix.concurrency.RetryPolicy]]. */
  def policy: RetryPolicy = RetryPolicy(maxAttempts, initialDelay, maxDelay, 2.0, jitter)
}

/** Ready-made retries. */
object ConflictRetry {

  /** No retries: a conflict fails the command at once. */
  val none: ConflictRetry = ConflictRetry(maxAttempts = 1)
}
