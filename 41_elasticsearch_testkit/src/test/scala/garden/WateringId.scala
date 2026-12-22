package dev.coilix.elasticsearch.testkit
package garden

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType

@ValueType
case class WateringId(value: String) extends AnyVal with EntityId {
  override type Target = Watering

  override def entityType: EntityType[Watering, WateringId] = Watering
}

object WateringId extends TimeOrderedIdType[WateringId](TypeCode(51))
