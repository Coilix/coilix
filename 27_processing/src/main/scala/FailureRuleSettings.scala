package dev.coilix.processing

import cats.syntax.all.*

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
 *   `process`, `state`, `emit`, `tick` or `acknowledge`
 * @param decision
 *   what follows a matching failure
 */
case class FailureRuleSettings(
  on:         Option[String] = None,
  errorClass: Option[String] = None,
  stage:      Option[String] = None,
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
    List(on, errorClass.map(name => s"error-class $name"), stage.map(name => s"at $name")).flatten match {
      case Nil   => "every error"
      case parts => parts.mkString(" ")
    }

  private def typeMatcher(loader: ClassLoader): Either[String, Throwable => Boolean] =
    on.fold(Right((_: Throwable) => true))(name => ExceptionTypes.load(name, loader).map(causedBy))

  private def causedBy(errorType: Class[?]): Throwable => Boolean =
    error => ErrorClassifier.causes(error).exists(errorType.isInstance)

  private def classMatcher: Either[String, ErrorClass => Boolean] =
    errorClass.fold(Right((_: ErrorClass) => true))(name =>
      ErrorClass.named(name).map(expected => (actual: ErrorClass) => actual == expected).toRight(unknownClass(name))
    )

  private def unknownClass(name: String): String =
    s"has unknown error-class '$name', expected transient, permanent or unclassified"

  private def stageOf: Either[String, Option[FailureStage]] =
    stage.traverse {
      case "process"     => Right(FailureStage.Process)
      case "state"       => Right(FailureStage.State)
      case "emit"        => Right(FailureStage.Emit)
      case "tick"        => Right(FailureStage.Tick)
      case "acknowledge" => Right(FailureStage.Acknowledge)
      case other         => Left(s"has unknown stage '$other', expected process, state, emit, tick or acknowledge")
    }
}
