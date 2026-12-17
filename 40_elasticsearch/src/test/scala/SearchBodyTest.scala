package dev.coilix.elasticsearch

import dev.coilix.elasticsearch.shipping.Shipment
import dev.coilix.entity.Cursor
import dev.coilix.entity.Page
import dev.coilix.entity.Query
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.Sort
import dev.coilix.entity.SortOrder
import io.circe.Json
import io.circe.parser.parse
import munit.FunSuite

final class SearchBodyTest extends FunSuite {

  private def json(text: String): Json = parse(text).fold(error => fail(error.getMessage), identity)

  private def search(page: Page, sort: List[Sort] = Nil): Search = Search(Query.All, sort, page)

  test("ends every order with the identifier, which breaks ties") {
    val body = SearchBody.of(Shipment, search(Page.first(10), List(Sort("depot", SortOrder.Descending))))
    assertEquals(
      body.map(_.hcursor.downField("sort").focus),
      Right(Some(json("""[{"depot": {"order": "desc"}}, {"document.id": {"order": "asc"}}]""")))
    )
    assertEquals(body.map(_.hcursor.downField("track_total_hits").focus), Right(Some(Json.True)))
  }

  test("reads a page of cursors after the sort values of its cursor") {
    val cursor = QueryJson.cursorOf(json("""["warsaw", "id-1"]"""))
    val body   = SearchBody.of(Shipment, search(Page.after(cursor, 5)))
    assertEquals(body.map(_.hcursor.downField("search_after").focus), Right(Some(json("""["warsaw", "id-1"]"""))))
    assertEquals(body.map(_.hcursor.downField("size").focus), Right(Some(Json.fromInt(5))))
    assertEquals(
      SearchBody.of(Shipment, search(Page.after(Cursor("nonsense"), 5))),
      Left(RepositoryError.InvalidCursor("shipment", "nonsense"))
    )
  }

  test("reads a page by offset up to the window of Elasticsearch and rejects deeper pages") {
    val body = SearchBody.of(Shipment, search(Page.offset(20, 10)))
    assertEquals(body.map(_.hcursor.downField("from").focus), Right(Some(Json.fromInt(20))))
    assertEquals(
      SearchBody.of(Shipment, search(Page.offset(Page.MaxWindow, 1))),
      Left(RepositoryError.PageTooDeep("shipment", Page.MaxWindow, 1, Page.MaxWindow))
    )
  }

  test("gives the cursor of the next page only after a full page of cursors") {
    val hits = List(json("""{"sort": ["a", "1"]}"""), json("""{"sort": ["b", "2"]}"""))
    assertEquals(SearchBody.nextOf(Page.first(2), hits), Some(QueryJson.cursorOf(json("""["b", "2"]"""))))
    assertEquals(SearchBody.nextOf(Page.first(3), hits), None)
    assertEquals(SearchBody.nextOf(Page.offset(0, 2), hits), None)
  }
}
