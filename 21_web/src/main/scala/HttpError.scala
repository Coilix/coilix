package dev.coilix.web

/**
 * An error of an endpoint that knows how it is answered, so an endpoint returning it in `EitherT` needs no converter:
 *
 * ```scala
 * enum VehicleError extends HttpError {
 *   case NotFound(vin: String)
 *
 *   override def problem: HttpProblem =
 *     this match {
 *       case NotFound(vin) => HttpProblem(Status.NotFound, "vehicle.not-found", s"No vehicle $vin", Map("vin" -> vin))
 *     }
 * }
 * ```
 */
trait HttpError {

  /** The problem the error is answered with. */
  def problem: HttpProblem
}
