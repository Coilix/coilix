package dev.coilix.entity

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/** Why the entity types of an application cannot work together, found by [[dev.coilix.entity.Entities.errors]]. */
enum EntityError extends Translatable {

  /**
   * Two entity types have the same type code.
   *
   * @param entities
   *   the names of the types
   */
  case DuplicateTypeCode(code: Int, entities: List[String])

  /**
   * A name or a former name of an entity type is also a name of another type.
   *
   * @param entities
   *   the names of the types
   */
  case DuplicateName(name: String, entities: List[String])

  /** An entity type is partitioned by time but its identifiers are not time-ordered. */
  case PartitionedWithoutTime(entity: String)

  override def text: Message =
    this match {
      case error: DuplicateTypeCode      => EntityMessages.duplicateTypeCode(error)
      case error: DuplicateName          => EntityMessages.duplicateName(error)
      case error: PartitionedWithoutTime => EntityMessages.partitionedWithoutTime(error)
    }
}
