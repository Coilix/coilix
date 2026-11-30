package dev.coilix.web
package garage

import dev.coilix.annotation.Component

/** Answers unknown and locked vehicles; lost ones are left to nobody. */
@Component
final class VehicleErrors extends HttpErrorConverter[VehicleError] {
  override def convert(error: VehicleError): Option[HttpProblem] =
    error match {
      case VehicleError.Unknown(vin) => Some(HttpProblem(Status.NotFound, "vehicle.unknown", s"No vehicle $vin", Map("vin" -> vin)))
      case VehicleError.Locked(vin)  => Some(HttpProblem(Status.Conflict, "vehicle.locked", s"Vehicle $vin is locked"))
      case VehicleError.Lost(_)      => None
    }
}
