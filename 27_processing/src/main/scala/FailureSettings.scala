package dev.coilix.processing

import cats.syntax.all.*

/**
 * `failures` in the configuration of a processor, or under `defaults`, which replaces parts of the
 * [[dev.coilix.processing.FailureHandling]] of a [[dev.coilix.processing.StatelessProcessor]]: `rules` replace all rules of
 * the code, `poison` its `poisonAfter` and `otherwise` its decision when no rule matches. A part that is not set keeps the code.
 *
 * ```yaml
 * coilix.processors:
 *   payment-booking:
 *     failures:
 *       rules:
 *         - error-class: transient
 *           decision: { name: retry, attempts: 5, after-retries: pause, pause: 1m }
 *         - on: com.example.InvalidPaymentException
 *           decision: { name: dead-letter }
 *       poison: { after: 3, decision: { name: stop } }
 *       otherwise: { name: restart }
 * ```
 *
 * @param rules
 *   the rules, in order
 * @param poison
 *   the decision for elements that keep failing
 * @param otherwise
 *   the decision when no rule matches
 */
case class FailureSettings(
  rules:     Option[List[FailureRuleSettings]] = None,
  poison:    Option[PoisonSettings]            = None,
  otherwise: Option[FailureDecisionSettings]   = None
) {

  /** These settings with each missing part taken from `fallback`. */
  def orElse(fallback: FailureSettings): FailureSettings =
    FailureSettings(rules.orElse(fallback.rules), poison.orElse(fallback.poison), otherwise.orElse(fallback.otherwise))

  /**
   * The failure handling of the code with the parts these settings replace, with exception types loaded by `loader`.
   *
   * @return
   *   the handling, or the problem of every invalid rule and decision
   */
  def applyTo(code: FailureHandling, loader: ClassLoader): Either[List[String], FailureHandling] =
    (replacedRules(code, loader), replacedPoison(code), replacedFallback(code)).parMapN(FailureHandling(_, _, _))

  private def replacedRules(code: FailureHandling, loader: ClassLoader): Either[List[String], List[FailureRule]] =
    rules.fold(Right(code.rules))(_.zipWithIndex.parTraverse((settings, index) => numbered(settings, index, loader)))

  private def numbered(settings: FailureRuleSettings, index: Int, loader: ClassLoader): Either[List[String], FailureRule] =
    settings.rule(loader).left.map(problem => List(s"rule ${index + 1} $problem"))

  private def replacedPoison(code: FailureHandling): Either[List[String], Option[PoisonRule]] =
    poison.fold(Right(code.poison))(_.rule.bimap(problem => List(s"poison $problem"), Some(_)))

  private def replacedFallback(code: FailureHandling): Either[List[String], FailureDecision] =
    otherwise.fold(Right(code.fallback))(_.decision.left.map(problem => List(s"otherwise $problem")))
}
