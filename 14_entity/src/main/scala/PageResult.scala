package dev.coilix.entity

/**
 * A page of documents.
 *
 * @param next
 *   the cursor of the next page, or `None` on the last page and for a page read with an offset
 * @param total
 *   the number of documents matching the query
 */
case class PageResult[E](items: List[Stored[E]], next: Option[Cursor], total: Long)
