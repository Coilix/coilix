package dev.coilix.demo
package records

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.IdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType

/** The identifier of a [[dev.coilix.demo.records.VehicleRecord]], made from the identification number of the vehicle. */
@ValueType
case class VehicleRecordId(value: String) extends AnyVal with EntityId {
  override type Target = VehicleRecord

  override def entityType: EntityType[VehicleRecord, VehicleRecordId] = VehicleRecord
}

/** Makes identifiers of vehicle records. */
object VehicleRecordId extends IdType[VehicleRecordId](TypeCode(1))
