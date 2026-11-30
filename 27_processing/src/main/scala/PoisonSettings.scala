package dev.coilix.processing

/**
 * `poison` of `failures` in the configuration of a processor, which replaces
 * [[dev.coilix.processing.FailureHandling.poisonAfter]] of its code.
 *
 * ```yaml
 * poison: { after: 3, decision: { name: dead-letter } }
 * ```
 *
 * @param after
 *   the delivery from which a failing element counts as poison
 * @param decision
 *   what follows the failure of a poison element
 */
case class PoisonSettings(after: Int, decision: FailureDecisionSettings) {

  /** The poison rule, or the problem with its decision. */
  def rule: Either[String, PoisonRule] = decision.decision.map(PoisonRule(after, _))
}
