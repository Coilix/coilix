package dev.coilix.elasticsearch.testkit
package garden

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType

@ValueType
case class PlantId(value: String) extends AnyVal with EntityId {
  override type Target = Plant

  override def entityType: EntityType[Plant, PlantId] = Plant
}

object PlantId extends TimeOrderedIdType[PlantId](TypeCode(50))
