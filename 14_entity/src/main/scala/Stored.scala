package dev.coilix.entity

/**
 * An entity as it is stored: the entity of the application and the information the store keeps about its document. The
 * store writes both as one document and splits it again when it reads it.
 */
case class Stored[E](entity: E, document: DocumentInfo) {

  /** The same document with another entity, keeping the revision, to write a change of the entity. */
  def withEntity(changed: E): Stored[E] = copy(entity = changed)

  /** The same document with the entity changed by `change`. */
  def map(change: E => E): Stored[E] = withEntity(change(entity))
}
