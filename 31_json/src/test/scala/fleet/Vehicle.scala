package dev.coilix.json
package fleet

import dev.coilix.common.shape.Shape

case class Vehicle(vin: Vin, internalId: Long, registeredAt: String, mileage: Int = 0, notes: Option[String], plate: String)

object Vehicle {
  given JsonObject[Vehicle] = JsonObject.shaped(
    Shape[Vehicle]
      .removeField(_.internalId, readAs = -1L)
      .removeField(_.mileage)
      .removeField(_.notes)
      .renameField(_.registeredAt, "since")
      .addField("kind", _ => "car")
      .addField("vinLength", _.vin.value.length)
      .beforeEncode(vehicle => vehicle.copy(plate = vehicle.plate.toUpperCase))
      .afterDecode(vehicle => vehicle.copy(plate = vehicle.plate.trim))
  )
}
