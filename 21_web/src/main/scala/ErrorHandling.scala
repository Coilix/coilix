package dev.coilix.web

/**
 * How the errors of type `E` of one endpoint become problems, built by [[dev.coilix.web.HttpEndpoints]]: the converters of the
 * endpoint and of its trait in this order, then the problem of an [[dev.coilix.web.HttpError]], then the
 * [[dev.coilix.web.FallbackErrorConverter]] of the application.
 *
 * @param converters
 *   the converters of the endpoint and its trait, in order
 * @param own
 *   the problem the error knows itself, when `E` is an [[dev.coilix.web.HttpError]]
 */
case class ErrorHandling[E](converters: List[HttpErrorConverter[E]], own: Option[E => HttpProblem]) {

  /** The problem for the error, or `None` when nothing handles it. */
  def problemOf(error: E, fallback: Option[FallbackErrorConverter]): Option[HttpProblem] =
    converters.view
      .flatMap(_.convert(error))
      .headOption
      .orElse(own.map(_(error)))
      .orElse(fallback.flatMap(_.convert(error)))
}
