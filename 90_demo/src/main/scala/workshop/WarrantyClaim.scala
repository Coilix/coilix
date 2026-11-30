package dev.coilix.demo
package workshop

import dev.coilix.demo.vehicle.Vin

/**
 * A claim to the manufacturer for a fault code read from a vehicle of the fleet.
 *
 * @param vin
 *   the vehicle
 * @param faultCode
 *   the fault code the claim covers
 */
case class WarrantyClaim(vin: Vin, faultCode: String) {

  /** The identifier of the claim, such as `WVWZZZ1KZ6W000001/P0301`. */
  def id: String = s"${vin.value}/$faultCode"
}
