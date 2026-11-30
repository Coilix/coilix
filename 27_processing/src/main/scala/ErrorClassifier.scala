package dev.coilix.processing

/**
 * Tells the [[dev.coilix.processing.ErrorClass]] of an error for every processor of the application.
 *
 * The `processing` module provides a [[dev.coilix.processing.ConfiguredErrorClassifier]] with the exception types listed
 * under `coilix.processors.error-classes`; an application replaces it with its own bean of this type, for example one that
 * reads the status code of an HTTP error:
 *
 * ```scala
 * @Component
 * final class HttpErrorClassifier extends ErrorClassifier {
 *   override def classify(error: Throwable): ErrorClass =
 *     error match {
 *       case http: HttpStatusException if http.status >= 500 => ErrorClass.Transient
 *       case _: HttpStatusException                          => ErrorClass.Permanent
 *       case _                                               => ErrorClass.Unclassified
 *     }
 * }
 * ```
 */
trait ErrorClassifier {

  /** The class of the error. */
  def classify(error: Throwable): ErrorClass
}

/** The default classifier and the causes of an error. */
object ErrorClassifier {

  /** A [[dev.coilix.processing.ConfiguredErrorClassifier]] with the default exception types. */
  def default: ErrorClassifier = ConfiguredErrorClassifier.default

  private val maxCauses = 32

  /** The error followed by its causes, without repetitions and at most 32. */
  def causes(error: Throwable): List[Throwable] =
    LazyList.iterate(Option(error))(_.flatMap(current => Option(current.getCause))).take(maxCauses).flatten.toList.distinct
}
