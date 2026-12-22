package dev.coilix.entity
package garage

import dev.coilix.common.id.CanonicalKey
import dev.coilix.common.id.DeterministicIdType
import dev.coilix.common.id.TypeCode

case class VinId(value: String) extends AnyVal with EntityId {
  override type Target = Vehicle

  override def entityType: EntityType[Vehicle, VinId] = Vehicle
}

object VinId extends DeterministicIdType[VinId](TypeCode(13)) {

  case class Named(name: String) extends Key derives CanonicalKey

  def named(name: String): VinId = ofKey(Named(name))
}
