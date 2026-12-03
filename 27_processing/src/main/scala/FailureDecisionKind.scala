package dev.coilix.processing

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** The name of a [[dev.coilix.processing.FailureDecision]] in the configuration, `name` and `after-retries` of a decision. */
@Enumerated(ignoreCase = true)
enum FailureDecisionKind {

  /** [[dev.coilix.processing.FailureDecision.Restart]]. */
  @EnumName("restart") case Restart

  /** [[dev.coilix.processing.FailureDecision.Stop]]. */
  @EnumName("stop") case Stop

  /** [[dev.coilix.processing.FailureDecision.Skip]]. */
  @EnumName("skip") case Skip

  /** [[dev.coilix.processing.FailureDecision.DeadLetter]]. */
  @EnumName("dead-letter") case DeadLetter

  /** [[dev.coilix.processing.FailureDecision.Pause]] for `pause`. */
  @EnumName("pause") case Pause

  /** [[dev.coilix.processing.FailureDecision.Retry]] with `attempts`, `backoff` and `after-retries`. */
  @EnumName("retry") case Retry
}
