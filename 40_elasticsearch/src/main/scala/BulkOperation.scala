package dev.coilix.elasticsearch

import dev.coilix.entity.DocumentInfo
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityType
import dev.coilix.entity.Revision
import dev.coilix.entity.Stored

/**
 * One document of a bulk write: a new one, or a replacement of a stored one that checks its revision.
 *
 * @param before
 *   the stored entity that the write replaces, or `None` for a new one
 * @param target
 *   the index or alias to write to
 */
case class BulkOperation[E](id: String, entity: E, document: DocumentInfo, before: Option[Stored[E]], target: String) {

  /** The revision that the write checks, when it replaces a stored entity. */
  def revision: Option[Revision] = before.flatMap(_.document.revision)

  /** The action of the bulk request, `create` or `index`. */
  def action: String = if (before.isEmpty) "create" else "index"
}

/** Operations of bulk writes. */
object BulkOperation {

  /** Writes a new `entity`. */
  def create[E <: Entity](entityType: EntityType[E, ?], index: EntityIndex, entity: E, document: DocumentInfo): BulkOperation[E] = {
    val id = entity.id
    BulkOperation(id.value, entity, document, None, index.indexOf(id))
  }

  /** Replaces `before` with `entity`. */
  def replace[E <: Entity](
    entityType: EntityType[E, ?],
    index:      EntityIndex,
    entity:     E,
    document:   DocumentInfo,
    before:     Stored[E]
  ): BulkOperation[E] = {
    val id = entity.id
    BulkOperation(id.value, entity, document, Some(before), before.document.index.getOrElse(index.indexOf(id)))
  }
}
