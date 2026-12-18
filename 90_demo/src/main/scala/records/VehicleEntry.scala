package dev.coilix.demo
package records

import dev.coilix.entity.Entity
import dev.coilix.entity.SearchField

/** A document about one vehicle, such as a service order or a fault read from it. */
trait VehicleEntry extends Entity {

  /** The vehicle. */
  def vehicle: VehicleRecordId
}

/** The fields that every document about a vehicle has. */
object VehicleEntry {

  /** The vehicle. */
  val vehicle: SearchField[VehicleRecordId] = SearchField("vehicle")
}
