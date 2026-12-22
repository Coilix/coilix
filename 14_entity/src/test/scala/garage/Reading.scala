package dev.coilix.entity
package garage

import dev.coilix.entity.NoDocument

case class Reading(id: ReadingId) extends Entity {
  override type Self = Reading

  override type Id = ReadingId
}

object Reading extends EntityType[Reading, ReadingId](ReadingId) {

  override def document: EntityDocument[Reading] = NoDocument()

  override def partitioning: Partitioning = Partitioning.Day
}
