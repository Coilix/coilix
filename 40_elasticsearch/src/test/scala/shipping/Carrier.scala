package dev.coilix.elasticsearch
package shipping

import dev.coilix.annotation.Registered
import dev.coilix.annotation.ValueType
import dev.coilix.common.id.IdKind
import dev.coilix.common.id.IdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityCache
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType
import dev.coilix.json.JsonObject
import scala.concurrent.duration.DurationInt

@ValueType
case class CarrierId(value: String) extends AnyVal with EntityId {
  override type Target = Carrier

  override def entityType: EntityType[Carrier, CarrierId] = Carrier
}

object CarrierId extends IdType[CarrierId](TypeCode(42))

case class Carrier(id: CarrierId, name: String, trucks: Int) extends Entity derives JsonObject {
  override type Self = Carrier

  override type Id = CarrierId
}

@Registered
object Carrier extends EntityType[Carrier, CarrierId](CarrierId) {

  override lazy val document: EntityDocument[Carrier] = ElasticsearchDocument.derived[Carrier]

  override def idKind: IdKind = IdKind.Deterministic

  override def cache: Option[EntityCache] = Some(EntityCache(100, 10.minutes))
}
