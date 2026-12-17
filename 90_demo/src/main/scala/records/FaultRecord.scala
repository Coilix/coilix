package dev.coilix.demo
package records

import dev.coilix.annotation.Registered
import dev.coilix.elasticsearch.ElasticsearchDocument
import dev.coilix.entity.DateFormat
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityType
import dev.coilix.entity.Partitioning
import dev.coilix.entity.SearchField
import dev.coilix.json.JsonObject

/**
 * A fault code read from a module of a vehicle.
 *
 * @param readAt
 *   when it was read, in milliseconds since the epoch, as the testers report it
 */
case class FaultRecord(
  id:                                         FaultRecordId,
  vehicle:                                    VehicleRecordId,
  module:                                     String,
  code:                                       String,
  @DateFormat(DateFormat.EpochMillis) readAt: Long
) extends Entity derives JsonObject {
  override type Self = FaultRecord

  override type Id = FaultRecordId
}

/**
 * Fault records, many for each vehicle and never changed, so every month has an index of its own and documents keep no
 * authors and access.
 */
@Registered(name = "fault-reading")
object FaultRecord extends EntityType[FaultRecord, FaultRecordId](FaultRecordId) {

  /** The vehicle. */
  val vehicle: SearchField[VehicleRecordId] = SearchField("vehicle")

  /** The fault code. */
  val code: SearchField[String] = SearchField("code")

  /** When the fault was read. */
  val readAt: SearchField[Long] = SearchField("readAt")

  override lazy val document: EntityDocument[FaultRecord] = ElasticsearchDocument.derived[FaultRecord]

  override def partitioning: Partitioning = Partitioning.Month

  override def documentFields: Boolean = false
}
