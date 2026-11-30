package dev.coilix.processing

import cats.syntax.all.*
import dev.coilix.config.ConfigurationException

/**
 * The default [[dev.coilix.processing.ErrorClassifier]]: an error is `Permanent` or `Transient` when it or one of its causes
 * is an instance of a type listed for that class under `coilix.processors.error-classes`, and `Unclassified` otherwise.
 *
 * @param transient
 *   the types of transient errors
 * @param permanent
 *   the types of permanent errors, checked first
 */
case class ConfiguredErrorClassifier(transient: List[Class[?]], permanent: List[Class[?]]) extends ErrorClassifier {

  override def classify(error: Throwable): ErrorClass = {
    val causes = ErrorClassifier.causes(error)
    if (matches(permanent, causes)) ErrorClass.Permanent
    else if (matches(transient, causes)) ErrorClass.Transient
    else ErrorClass.Unclassified
  }

  private def matches(types: List[Class[?]], causes: List[Throwable]): Boolean =
    types.exists(errorType => causes.exists(errorType.isInstance))
}

/** Creating classifiers from their settings. */
object ConfiguredErrorClassifier {

  /** The classifier with the types of [[dev.coilix.processing.ErrorClassSettings]] defaults. */
  def default: ConfiguredErrorClassifier =
    from(ErrorClassSettings(), getClass.getClassLoader).fold(problem => throw ConfigurationException(problem), identity)

  /**
   * The classifier with the types of `settings`, loaded with `loader`.
   *
   * @return
   *   the classifier, or the problem with a name that is not the class of an exception
   */
  def from(settings: ErrorClassSettings, loader: ClassLoader): Either[String, ConfiguredErrorClassifier] =
    (loaded(settings.transient, loader, "transient"), loaded(settings.permanent, loader, "permanent")).mapN(
      ConfiguredErrorClassifier(_, _)
    )

  private def loaded(names: List[String], loader: ClassLoader, errorClass: String): Either[String, List[Class[?]]] =
    names.traverse(name =>
      ExceptionTypes.load(name, loader).left.map(problem => s"${ErrorClassSettings.path}.$errorClass: $problem")
    )
}
