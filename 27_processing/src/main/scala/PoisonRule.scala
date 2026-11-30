package dev.coilix.processing

/**
 * The decision for an element that keeps failing across restarts, set with
 * [[dev.coilix.processing.FailureHandling.poisonAfter]].
 *
 * @param deliveries
 *   the delivery of the element, counted from 1, from which a failure takes `decision`
 * @param decision
 *   what follows the failure of such an element, before any other rule
 */
case class PoisonRule(deliveries: Int, decision: FailureDecision) {

  /** The decision for a failure of the delivery `delivery` at `stage`, when the element counts as poison there. */
  def decide(delivery: Int, stage: FailureStage): Option[FailureDecision] =
    Option.when(delivery >= deliveries && (stage.allowsLoss || !decision.dropsElement))(decision)

  /** The reason why this rule is invalid, if it is. */
  def problem: Option[String] =
    Option
      .when(deliveries < 1)(s"poisonAfter($deliveries) needs at least 1 delivery")
      .orElse(decision.problem.map(reason => s"poisonAfter($deliveries) $reason"))
}
