package com.example
package json

import dev.coilix.common.shape.Shape
import dev.coilix.json.JsonObject

final case class Shipment(id: ParcelId, warehouseRow: Int, sentAt: String, weightGrams: Int, carrier: Option[String] = None)

object Shipment {
  given JsonObject[Shipment] = JsonObject.shaped(
    Shape[Shipment]
      .removeField(_.warehouseRow, readAs = 0)
      .renameField(_.sentAt, "sent")
      .addField("weightKg", shipment => shipment.weightGrams / 1000.0)
      .afterDecode(shipment => shipment.copy(carrier = shipment.carrier.map(_.trim)))
  )
}
