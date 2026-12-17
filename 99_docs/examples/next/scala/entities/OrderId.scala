package com.example
package entities

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.IdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType

@ValueType
case class OrderId(value: String) extends AnyVal with EntityId {
  override type Target = Order

  override def entityType: EntityType[Order, OrderId] = Order
}

object OrderId extends IdType[OrderId](TypeCode(1))
