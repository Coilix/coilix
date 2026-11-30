package dev.coilix.demo
package workshop

import dev.coilix.demo.vehicle.Vin

/**
 * One reading of a fault scan of a vehicle.
 *
 * @param vin
 *   the scanned vehicle
 * @param faultCode
 *   the fault code read, or `None` when the scan of the vehicle is complete
 */
case class FaultReading(vin: Vin, faultCode: Option[String])
