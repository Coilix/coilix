package dev.coilix.processing

/**
 * One rule of a [[dev.coilix.processing.FailureHandling]].
 *
 * A rule without a stage applies wherever its decision is allowed, so a rule that drops elements does not apply to a failed
 * acknowledgement. A rule with a stage applies only there, and a stage that does not allow its decision is a startup error.
 *
 * @param description
 *   what the rule matches, for logs and startup errors
 * @param stage
 *   the only stage the rule applies to, or any stage
 * @param matches
 *   whether the rule applies to the error with its class from the [[dev.coilix.processing.ErrorClassifier]]
 * @param decision
 *   what follows a matching failure
 */
case class FailureRule(
  description: String,
  stage:       Option[FailureStage],
  matches: (Throwable, ErrorClass) => Boolean,
  decision:    FailureDecision
) {

  /** Whether the rule decides about `error` of class `errorClass` at `at`. */
  def appliesTo(error: Throwable, errorClass: ErrorClass, at: FailureStage): Boolean =
    stage.fold(at.allowsLoss || !decision.dropsElement)(_ == at) && matches(error, errorClass)

  /** The reason why this rule is invalid, if it is. */
  def problem: Option[String] =
    decision.problem.map(reason => s"rule $description $reason").orElse(stageProblem)

  private def stageProblem: Option[String] =
    stage.collect {
      case FailureStage.Prepare                          =>
        s"rule $description handles failures of prepare, which always go through the restart policy"
      case at if decision.dropsElement && !at.allowsLoss =>
        s"rule $description drops the element at stage $at, where only Retry, Pause, Restart and Stop are allowed"
    }
}
