package com.example
package entities

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.CanonicalKey
import dev.coilix.common.id.DeterministicIdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType

@ValueType
case class ProductId(value: String) extends AnyVal with EntityId {
  override type Target = Product

  override def entityType: EntityType[Product, ProductId] = Product
}

object ProductId extends DeterministicIdType[ProductId](TypeCode(2)) {

  case class BySku(sku: String) extends Key derives CanonicalKey
}
