package dev.coilix.entity
package garage

import dev.coilix.common.id.CanonicalKey
import dev.coilix.common.id.DeterministicIdType
import dev.coilix.common.id.TypeCode

case class ReadingId(value: String) extends AnyVal with EntityId {
  override type Target = Reading

  override def entityType: EntityType[Reading, ReadingId] = Reading
}

object ReadingId extends DeterministicIdType[ReadingId](TypeCode(40)) {

  case class Named(name: String) extends Key derives CanonicalKey

  def named(name: String): ReadingId = ofKey(Named(name))
}
