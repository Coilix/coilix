package dev.coilix.entity

/**
 * What a write did: the kind of change and the document before and after it, as the store saw them.
 *
 * @param before
 *   the document before the change; `None` for a created one
 * @param after
 *   the document after the change, with its new revision; `None` for a deleted one
 */
case class Change[E <: Entity](entityType: EntityType[E, ?], kind: ChangeKind, before: Option[Stored[E]], after: Option[Stored[E]])
