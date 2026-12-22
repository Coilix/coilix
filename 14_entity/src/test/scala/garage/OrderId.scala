package dev.coilix.entity
package garage

import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode

case class OrderId(value: String) extends AnyVal with EntityId {
  override type Target = ServiceOrder

  override def entityType: EntityType[ServiceOrder, OrderId] = ServiceOrder
}

object OrderId extends TimeOrderedIdType[OrderId](TypeCode(12))
