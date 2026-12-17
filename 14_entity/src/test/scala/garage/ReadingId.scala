package dev.coilix.entity
package garage

import dev.coilix.common.id.IdType
import dev.coilix.common.id.TypeCode

case class ReadingId(value: String) extends AnyVal with EntityId {
  override type Target = Reading

  override def entityType: EntityType[Reading, ReadingId] = Reading
}

object ReadingId extends IdType[ReadingId](TypeCode(40))
