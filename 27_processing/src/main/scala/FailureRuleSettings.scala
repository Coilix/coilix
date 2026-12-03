package dev.coilix.processing

import java.util.Locale

/**
 * A rule of `failures` in the configuration of a processor; it matches the exception type `on`, the error class `error-class`
 * or every error, optionally only at `stage`.
 *
 * ```yaml
 * - on: java.net.SocketTimeoutException
 *   decision: { name: retry, attempts: 5, after-retries: pause, pause: 1m }
 * - error-class: permanent
 *   decision: { name: dead-letter }
 * - stage: acknowledge
 *   decision: { name: retry, attempts: 10 }
 * ```
 *
 * @param on
 *   the fully qualified name of the exception type, also matched as a cause
 * @param errorClass
 *   `transient`, `permanent` or `unclassified`
 * @param stage
 *   `process`, `state`, `emit`, `tick` or `acknowledge`; `prepare` has no rules
 * @param decision
 *   what follows a matching failure
 */
case class FailureRuleSettings(
  on:         Option[String]       = None,
  errorClass: Option[ErrorClass]   = None,
  stage:      Option[FailureStage] = None,
  decision:   FailureDecisionSettings
) {

  /**
   * The rule, with the exception type loaded by `loader`.
   *
   * @return
   *   the rule, or the problem with its keys
   */
  def rule(loader: ClassLoader): Either[String, FailureRule] =
    for {
      byType  <- typeMatcher(loader)
      byClass <- classMatcher
      at      <- stageOf
      decided <- decision.decision
    } yield FailureRule(description, at, (error, actual) => byType(error) && byClass(actual), decided)

  private def description: String =
    List(on, errorClass.map(named => s"error-class ${lower(named)}"), stage.map(at => s"at ${lower(at)}")).flatten match {
      case Nil   => "every error"
      case parts => parts.mkString(" ")
    }

  private def typeMatcher(loader: ClassLoader): Either[String, Throwable => Boolean] =
    on.fold(Right((_: Throwable) => true))(name => ExceptionTypes.load(name, loader).map(causedBy))

  private def causedBy(errorType: Class[?]): Throwable => Boolean =
    error => ErrorClassifier.causes(error).exists(errorType.isInstance)

  private def lower(value: Any): String =
    value.toString.toLowerCase(Locale.ROOT)

  private def classMatcher: Either[String, ErrorClass => Boolean] =
    Right(actual => errorClass.forall(_ == actual))

  private def stageOf: Either[String, Option[FailureStage]] =
    stage match {
      case Some(FailureStage.Prepare) =>
        Left("has stage prepare, where no rule applies; expected process, state, emit, tick or acknowledge")
      case other                      => Right(other)
    }
}
