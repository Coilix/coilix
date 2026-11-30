package dev.coilix.processing

/**
 * The class of an error for the whole application, given by the [[dev.coilix.processing.ErrorClassifier]], so that
 * [[dev.coilix.processing.FailureHandling]] rules can match it instead of exception types.
 */
enum ErrorClass {

  /** An error that may pass by itself, such as a timeout or a refused connection; worth retrying. */
  case Transient

  /** An error that the same element will always cause, such as invalid data; not worth retrying. */
  case Permanent

  /** An error that the classifier does not know. */
  case Unclassified
}

/** Reading error classes. */
object ErrorClass {

  /** The class with the name `transient`, `permanent` or `unclassified`, ignoring case. */
  def named(name: String): Option[ErrorClass] = values.find(_.toString.equalsIgnoreCase(name))
}
