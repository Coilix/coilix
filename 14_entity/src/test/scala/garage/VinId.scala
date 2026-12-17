package dev.coilix.entity
package garage

import dev.coilix.common.id.IdType
import dev.coilix.common.id.TypeCode

case class VinId(value: String) extends AnyVal with EntityId {
  override type Target = Vehicle

  override def entityType: EntityType[Vehicle, VinId] = Vehicle
}

object VinId extends IdType[VinId](TypeCode(13))
