package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.demo.access.AccessError
import dev.coilix.demo.vehicle.Vin

/** The recall portal of the manufacturer, asked about the recalls of one vehicle. */
trait RecallPortal {

  /** The recall details of the vehicle, or `UnknownVehicle` for a vehicle the workshop does not service. */
  def details(vin: Vin): EitherIO[AccessError, String]

  /** Forgets the details read so far, after a new bulletin. */
  def refresh: IO[Unit]

  /** How many times the portal was asked. */
  def asked: Int
}
