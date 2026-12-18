package dev.coilix.entity
package garage

import dev.coilix.annotation.Registered
import dev.coilix.entity.NoDocument

case class Vehicle(id: VinId, vin: String) extends Entity {
  override type Self = Vehicle

  override type Id = VinId
}

@Registered
object Vehicle extends EntityType[Vehicle, VinId](VinId) {

  override def document: EntityDocument[Vehicle] = NoDocument()

}
