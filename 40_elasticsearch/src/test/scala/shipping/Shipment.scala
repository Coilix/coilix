package dev.coilix.elasticsearch
package shipping

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.IdKind
import dev.coilix.common.id.IdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType
import dev.coilix.entity.Partitioning
import dev.coilix.json.JsonObject

@ValueType
case class ShipmentId(value: String) extends AnyVal with EntityId {
  override type Target = Shipment

  override def entityType: EntityType[Shipment, ShipmentId] = Shipment
}

object ShipmentId extends IdType[ShipmentId](TypeCode(40))

case class Shipment(id: ShipmentId, depot: String, parcels: Int) extends Routed derives JsonObject {
  override type Self = Shipment

  override type Id = ShipmentId
}

object Shipment extends EntityType[Shipment, ShipmentId](ShipmentId) {

  override lazy val document: EntityDocument[Shipment] = ElasticsearchDocument.derived[Shipment]

  override def partitioning: Partitioning = Partitioning.Month
}

@ValueType
case class DepotId(value: String) extends AnyVal with EntityId {
  override type Target = Depot

  override def entityType: EntityType[Depot, DepotId] = Depot
}

object DepotId extends IdType[DepotId](TypeCode(41))

case class Depot(id: DepotId, city: String) extends Entity derives JsonObject {
  override type Self = Depot

  override type Id = DepotId
}

object Depot extends EntityType[Depot, DepotId](DepotId) {

  override lazy val document: EntityDocument[Depot] = ElasticsearchDocument.derived[Depot]

  override def idKind: IdKind = IdKind.Deterministic
}
