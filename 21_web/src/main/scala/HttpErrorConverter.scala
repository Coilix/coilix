package dev.coilix.web

/**
 * Turns errors of the domain, which know nothing of HTTP, into problems; a bean named by [[dev.coilix.web.ErrorConverter]]
 * on an endpoint or its trait:
 *
 * ```scala
 * @Component
 * final class VehicleErrors extends HttpErrorConverter[VehicleError] {
 *   override def convert(error: VehicleError): Option[HttpProblem] =
 *     error match {
 *       case VehicleError.Unknown(vin) => Some(HttpProblem(Status.NotFound, "vehicle.not-found", s"No vehicle $vin"))
 *       case _                         => None
 *     }
 * }
 * ```
 *
 * @tparam E
 *   the errors the converter handles
 */
trait HttpErrorConverter[-E] {

  /** The problem for the error, or `None` to leave it to the next converter. */
  def convert(error: E): Option[HttpProblem]
}
