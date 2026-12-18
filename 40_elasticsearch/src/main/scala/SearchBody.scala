package dev.coilix.elasticsearch

import dev.coilix.entity.Cursor
import dev.coilix.entity.EntityType
import dev.coilix.entity.Page
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.Sort
import io.circe.Json

/** The bodies of searches of pages and the cursors of their next pages. */
object SearchBody {

  /** The body of `search`, or why its page cannot be read: too deep for an offset, or a cursor that is not one. */
  def of(entityType: EntityType[?, ?], search: Search): Either[RepositoryError, Json] =
    of(entityType.name, search)

  /** The body of `search` of the entity types named `entity`, or why its page cannot be read. */
  def of(entity: String, search: Search): Either[RepositoryError, Json] = {
    val base = List(
      "query"            -> QueryJson.query(search.query),
      "sort"             -> QueryJson.sorts(Sort.withIdLast(search.sort)),
      "track_total_hits" -> Json.True
    )
    pageOf(entity, search.page).map(page => Json.fromFields(base ++ page))
  }

  /** The cursor of the page after `hits`, when a page of cursors was full. */
  def nextOf(page: Page, hits: List[Json]): Option[Cursor] =
    page match {
      case Page.First(size, _) if hits.size == size =>
        hits.lastOption.flatMap(_.hcursor.downField("sort").focus).map(QueryJson.cursorOf)
      case _                                        => None
    }

  private def pageOf(entity: String, page: Page): Either[RepositoryError, List[(String, Json)]] =
    page match {
      case Page.Offset(from, size)    => offsetOf(entity, from, size)
      case Page.First(size, None)     => Right(List("size" -> Json.fromInt(size)))
      case Page.First(size, Some(at)) => afterOf(entity, size, at)
    }

  private def offsetOf(entity: String, from: Int, size: Int): Either[RepositoryError, List[(String, Json)]] =
    if (from + size > Page.MaxWindow) Left(RepositoryError.PageTooDeep(entity, from, size, Page.MaxWindow))
    else Right(List("from" -> Json.fromInt(from), "size" -> Json.fromInt(size)))

  private def afterOf(entity: String, size: Int, cursor: Cursor): Either[RepositoryError, List[(String, Json)]] =
    QueryJson
      .valuesOf(cursor)
      .toRight(RepositoryError.InvalidCursor(entity, cursor.value))
      .map(values => List("size" -> Json.fromInt(size), "search_after" -> values))
}
