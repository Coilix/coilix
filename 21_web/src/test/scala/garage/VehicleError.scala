package dev.coilix.web
package garage

/** The errors of the test garage, which know nothing of HTTP. */
enum VehicleError {
  case Unknown(vin: String)

  case Locked(vin: String)

  case Lost(vin: String)
}
