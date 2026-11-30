package dev.coilix.processing

/** The first part of a [[dev.coilix.processing.FailureDecision.Retry]]: the delays between attempts. */
case class RetryBackoff(backoff: Backoff) {

  /** Retries at most `attempts` times; what follows the last failed attempt comes next. */
  def upTo(attempts: Int): RetryAttempts = RetryAttempts(backoff, attempts)
}
