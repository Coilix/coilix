package dev.coilix.demo
package records

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType

/** The identifier of a [[dev.coilix.demo.records.FaultRecord]]. */
@ValueType
case class FaultRecordId(value: String) extends AnyVal with EntityId {
  override type Target = FaultRecord

  override def entityType: EntityType[FaultRecord, FaultRecordId] = FaultRecord
}

/** Makes identifiers of fault records. */
object FaultRecordId extends TimeOrderedIdType[FaultRecordId](TypeCode(3))
