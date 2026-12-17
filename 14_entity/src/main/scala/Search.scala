package dev.coilix.entity

/**
 * A search of documents: the query, the order and the page.
 *
 * @param sort
 *   the order; the store ends it with the identifier of documents
 */
case class Search(query: Query = Query.All, sort: List[Sort] = Nil, page: Page = Page.first(Search.DefaultSize))

/** Defaults of searches. */
object Search {

  /** The size of a page when none is given. */
  val DefaultSize: Int = 20
}
