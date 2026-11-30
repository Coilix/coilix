package dev.coilix.web
package garage

import dev.coilix.annotation.Component

/** Answers locked vehicles with 423, before the converter of the trait. */
@Component
final class StrictErrors extends HttpErrorConverter[VehicleError] {
  override def convert(error: VehicleError): Option[HttpProblem] =
    error match {
      case VehicleError.Locked(vin) => Some(HttpProblem(Status(423), "vehicle.locked-hard", s"Vehicle $vin is locked for good"))
      case _                        => None
    }
}
