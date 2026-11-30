package dev.coilix.processing

/**
 * The exception types of each [[dev.coilix.processing.ErrorClass]], under `coilix.processors.error-classes`, as fully
 * qualified class names. An error belongs to a class when it or one of its causes is an instance of a listed type; `permanent`
 * is checked first.
 *
 * ```yaml
 * coilix.processors:
 *   error-classes:
 *     transient:
 *       - java.util.concurrent.TimeoutException
 *       - java.net.ConnectException
 *     permanent:
 *       - com.example.InvalidOrderException
 * ```
 *
 * @param transient
 *   the types of transient errors, by default timeouts and refused connections
 * @param permanent
 *   the types of permanent errors, none by default
 */
case class ErrorClassSettings(
  transient: List[String] = ErrorClassSettings.defaultTransient,
  permanent: List[String] = Nil
)

/** The default error classes. */
object ErrorClassSettings {

  /** The section of the settings. */
  val path: String = s"${ProcessingSettings.path}.error-classes"

  /** The transient types when the configuration lists none. */
  val defaultTransient: List[String] =
    List("java.util.concurrent.TimeoutException", "java.net.SocketTimeoutException", "java.net.ConnectException")
}
