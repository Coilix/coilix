package com.example
package entities

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType

@ValueType
case class StockReadingId(value: String) extends AnyVal with EntityId {
  override type Target = StockReading

  override def entityType: EntityType[StockReading, StockReadingId] = StockReading
}

object StockReadingId extends TimeOrderedIdType[StockReadingId](TypeCode(3))
