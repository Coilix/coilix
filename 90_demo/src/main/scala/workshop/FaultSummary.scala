package dev.coilix.demo
package workshop

import dev.coilix.demo.vehicle.Vin

/**
 * The fault codes of a vehicle after its scan is complete.
 *
 * @param vin
 *   the scanned vehicle
 * @param faultCodes
 *   the codes in the order they were read
 */
case class FaultSummary(vin: Vin, faultCodes: List[String])
