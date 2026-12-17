package dev.coilix.demo
package records

import dev.coilix.annotation.Registered
import dev.coilix.common.id.IdKind
import dev.coilix.demo.vehicle.Vin
import dev.coilix.elasticsearch.ElasticsearchDocument
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityCache
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityType
import dev.coilix.entity.IgnoreAbove
import dev.coilix.json.JsonObject
import scala.concurrent.duration.DurationInt

/**
 * What the workshop keeps about a vehicle it has seen.
 *
 * @param manual
 *   the address of the repair manual of the model
 */
case class VehicleRecord(id: VehicleRecordId, vin: Vin, model: String, @IgnoreAbove(512) manual: Option[String]) extends Entity
    derives JsonObject {
  override type Self = VehicleRecord

  override type Id = VehicleRecordId
}

/**
 * Vehicle records: one for each identification number, because the identifier is made from it, and kept in a cache, because
 * every order of the vehicle reads its record.
 */
@Registered(name = "vehicle")
object VehicleRecord extends EntityType[VehicleRecord, VehicleRecordId](VehicleRecordId) {

  override lazy val document: EntityDocument[VehicleRecord] = ElasticsearchDocument.derived[VehicleRecord]

  override def idKind: IdKind = IdKind.Deterministic

  override def cache: Option[EntityCache] = Some(EntityCache(maxSize = 1000, ttl = 10.minutes))

  /** The identifier of the record of the vehicle `vin`, the same on every replica. */
  def idOf(vin: Vin): VehicleRecordId = VehicleRecordId.ofKey(vin.value)

  /** A new record of a vehicle. */
  def of(vin: Vin, model: String): VehicleRecord = VehicleRecord(idOf(vin), vin, model, None)
}
