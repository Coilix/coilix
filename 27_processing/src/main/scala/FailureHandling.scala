package dev.coilix.processing

import scala.reflect.ClassTag

/**
 * How a [[dev.coilix.processing.StatelessProcessor]] handles a failed step of an element: rules checked in order, the
 * decision for poison elements and the decision when no rule matches.
 *
 * A rule matches by the type of the exception or of one of its causes, by its [[dev.coilix.processing.ErrorClass]], by the
 * stage or by a predicate. The poison rule goes
 * first: an element delivered for the `n`-th time, after restarts, takes its decision whatever failed, so one bad element
 * does not block a shard forever. Decisions that drop the element, `Skip` and `DeadLetter`, apply only to the `Process`
 * stage: a rule without a stage that would drop the element is passed over at other stages, and a rule set for such a stage is
 * a startup error. The builder starts from [[dev.coilix.processing.FailureHandling.default]]:
 *
 * ```scala
 * import dev.coilix.processing.FailureDecision.*
 *
 * override def failures: FailureHandling =
 *   FailureHandling
 *     .on[SocketTimeoutException](retry(Backoff.exponential(200.millis, 10.seconds)).upTo(5).thenPause(1.minute))
 *     .on[ValidationException](DeadLetter)
 *     .on(ErrorClass.Transient)(retry(Backoff.fixed(1.second)).upTo(3).thenRestart)
 *     .at(FailureStage.Acknowledge)(retry(Backoff.fixed(1.second)).upTo(10).thenRestart)
 *     .poisonAfter(3)(DeadLetter)
 *     .otherwise(Restart)
 * ```
 *
 * @param rules
 *   the rules, checked in order
 * @param poison
 *   the decision for elements that keep failing
 * @param fallback
 *   the decision when no rule matches; at a stage that does not allow it, `Restart`
 */
case class FailureHandling(rules: List[FailureRule], poison: Option[PoisonRule], fallback: FailureDecision) {

  /** Adds a rule for exceptions of type `E`, also as a cause of the thrown exception. */
  def on[E <: Throwable: ClassTag](decision: FailureDecision): FailureHandling = {
    val errorType = summon[ClassTag[E]].runtimeClass
    when(errorType.getName)(error => ErrorClassifier.causes(error).exists(errorType.isInstance))(decision)
  }

  /** Adds a rule for errors of `errorClass`, as the [[dev.coilix.processing.ErrorClassifier]] of the application tells. */
  def on(errorClass: ErrorClass)(decision: FailureDecision): FailureHandling =
    withRule(FailureRule(errorClass.toString.toLowerCase, None, (_, actual) => actual == errorClass, decision))

  /** Adds a rule for every failure at `stage`. */
  def at(stage: FailureStage)(decision: FailureDecision): FailureHandling =
    withRule(FailureRule(s"at $stage", Some(stage), (_, _) => true, decision))

  /** Adds a rule for failures that `predicate` accepts, named `description` in logs and startup errors. */
  def when(description: String)(predicate: Throwable => Boolean)(decision: FailureDecision): FailureHandling =
    withRule(FailureRule(description, None, (error, _) => predicate(error), decision))

  /** Takes `decision` for a failure of an element delivered `deliveries` times or more, before any rule. */
  def poisonAfter(deliveries: Int)(decision: FailureDecision): FailureHandling =
    copy(poison = Some(PoisonRule(deliveries, decision)))

  /** Takes `decision` when no rule matches. */
  def otherwise(decision: FailureDecision): FailureHandling = copy(fallback = decision)

  /** Adds `rule` after the existing rules. */
  def withRule(rule: FailureRule): FailureHandling = copy(rules = rules :+ rule)

  /** This handling with `replaced` instead of its rules. */
  def withRules(replaced: List[FailureRule]): FailureHandling = copy(rules = replaced)

  /**
   * The decision for `error` at `stage` of an element in its delivery `delivery`.
   *
   * @param delivery
   *   how many times the element came from its source, counted from 1
   * @param errorClass
   *   the class of the error from the [[dev.coilix.processing.ErrorClassifier]]
   */
  def decide(
    error:      Throwable,
    stage:      FailureStage,
    delivery:   Int,
    errorClass: ErrorClass = ErrorClass.Unclassified
  ): FailureDecision =
    poison
      .flatMap(_.decide(delivery, stage))
      .orElse(rules.find(_.appliesTo(error, errorClass, stage)).map(_.decision))
      .getOrElse(fallbackAt(stage))

  /** The reasons why these rules are invalid, empty when they are valid. */
  def problems: List[String] =
    rules.flatMap(_.problem) ++ poison.flatMap(_.problem) ++ fallback.problem.map(reason => s"otherwise $reason")

  private def fallbackAt(stage: FailureStage): FailureDecision =
    if (fallback.dropsElement && !stage.allowsLoss) FailureDecision.Restart else fallback
}

/** Building failure handling. */
object FailureHandling {

  /** Restarts the worker on every failure and stops the shard as `Failed` on the fifth delivery of a failing element. */
  val default: FailureHandling = FailureHandling(Nil, Some(PoisonRule(5, FailureDecision.Stop)), FailureDecision.Restart)

  /** [[dev.coilix.processing.FailureHandling.default]] with a rule for exceptions of type `E`. */
  def on[E <: Throwable: ClassTag](decision: FailureDecision): FailureHandling = default.on[E](decision)

  /** [[dev.coilix.processing.FailureHandling.default]] with a rule for errors of `errorClass`. */
  def on(errorClass: ErrorClass)(decision: FailureDecision): FailureHandling = default.on(errorClass)(decision)

  /** [[dev.coilix.processing.FailureHandling.default]] with a rule for every failure at `stage`. */
  def at(stage: FailureStage)(decision: FailureDecision): FailureHandling = default.at(stage)(decision)

  /** [[dev.coilix.processing.FailureHandling.default]] with a rule for failures that `predicate` accepts. */
  def when(description: String)(predicate: Throwable => Boolean)(decision: FailureDecision): FailureHandling =
    default.when(description)(predicate)(decision)

  /** [[dev.coilix.processing.FailureHandling.default]] with another decision for poison elements. */
  def poisonAfter(deliveries: Int)(decision: FailureDecision): FailureHandling = default.poisonAfter(deliveries)(decision)

  /** [[dev.coilix.processing.FailureHandling.default]] with another decision when no rule matches. */
  def otherwise(decision: FailureDecision): FailureHandling = default.otherwise(decision)
}
