package dev.coilix.demo
package records

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.CanonicalKey
import dev.coilix.common.id.DeterministicIdType
import dev.coilix.common.id.TypeCode
import dev.coilix.demo.vehicle.Vin
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType

/** The identifier of a [[dev.coilix.demo.records.VehicleRecord]], made from the identification number of the vehicle. */
@ValueType
case class VehicleRecordId(value: String) extends AnyVal with EntityId {
  override type Target = VehicleRecord

  override def entityType: EntityType[VehicleRecord, VehicleRecordId] = VehicleRecord
}

/** Makes identifiers of vehicle records. */
object VehicleRecordId extends DeterministicIdType[VehicleRecordId](TypeCode(1)) {

  /** The key of the record of a vehicle: its identification number. */
  case class ByVin(vin: Vin) extends Key derives CanonicalKey
}
