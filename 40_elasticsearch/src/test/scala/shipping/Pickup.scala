package dev.coilix.elasticsearch
package shipping

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType
import dev.coilix.entity.Text
import dev.coilix.json.JsonObject

@ValueType
case class PickupId(value: String) extends AnyVal with EntityId {
  override type Target = Pickup

  override def entityType: EntityType[Pickup, PickupId] = Pickup
}

object PickupId extends TimeOrderedIdType[PickupId](TypeCode(43))

case class Pickup(id: PickupId, depot: String, parcels: String, @Text note: String) extends Routed derives JsonObject {
  override type Self = Pickup

  override type Id = PickupId
}

object Pickup extends EntityType[Pickup, PickupId](PickupId) {

  override lazy val document: EntityDocument[Pickup] = ElasticsearchDocument.derived[Pickup]
}
