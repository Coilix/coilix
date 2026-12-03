package dev.coilix.processing

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/**
 * The class of an error for the whole application, given by the [[dev.coilix.processing.ErrorClassifier]], so that
 * [[dev.coilix.processing.FailureHandling]] rules can match it instead of exception types.
 *
 * In the configuration the classes are named `transient`, `permanent` and `unclassified`.
 */
@Enumerated(ignoreCase = true)
enum ErrorClass {

  /** An error that may pass by itself, such as a timeout or a refused connection; worth retrying. */
  @EnumName("transient") case Transient

  /** An error that the same element will always cause, such as invalid data; not worth retrying. */
  @EnumName("permanent") case Permanent

  /** An error that the classifier does not know. */
  @EnumName("unclassified") case Unclassified
}

/** Reading error classes. */
object ErrorClass {

  /** The class with the name `transient`, `permanent` or `unclassified`, ignoring case. */
  def named(name: String): Option[ErrorClass] = values.find(_.toString.equalsIgnoreCase(name))
}
