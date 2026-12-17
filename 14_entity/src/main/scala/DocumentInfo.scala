package dev.coilix.entity

import java.time.Instant

/**
 * What the store keeps about a document besides the entity. Coilix fills the times, authors and access when the document is
 * written; the revision and the index come from the store when it is read and are not kept in the document.
 *
 * @param createdBy
 *   the user who created the document, when known
 * @param modifiedBy
 *   the user who changed the document last, when known
 * @param access
 *   who the document belongs to; `None` for an entity type without document fields
 * @param revision
 *   the revision read from the store; `None` for a document not read from it
 * @param index
 *   the index the document was read from
 */
case class DocumentInfo(
  createdAt:  Option[Instant],
  createdBy:  Option[String],
  modifiedAt: Option[Instant],
  modifiedBy: Option[String],
  access:     Option[Access],
  revision:   Option[Revision],
  index:      Option[String]
)

/** Documents not read from a store. */
object DocumentInfo {

  /** The information of a document that was not written yet. */
  val empty: DocumentInfo = DocumentInfo(None, None, None, None, None, None, None)
}
