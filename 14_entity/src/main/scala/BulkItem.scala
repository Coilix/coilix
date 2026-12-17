package dev.coilix.entity

/**
 * The result of one document of a bulk write.
 *
 * @param result
 *   the change, or why the document was not written
 */
case class BulkItem[E <: Entity](id: String, result: Either[RepositoryError, Change[E]])
