package dev.coilix.demo
package records

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType

/** The identifier of a [[dev.coilix.demo.records.ServiceOrder]]. */
@ValueType
case class ServiceOrderId(value: String) extends AnyVal with EntityId {
  override type Target = ServiceOrder

  override def entityType: EntityType[ServiceOrder, ServiceOrderId] = ServiceOrder
}

/** Makes identifiers of service orders. */
object ServiceOrderId extends TimeOrderedIdType[ServiceOrderId](TypeCode(2))
