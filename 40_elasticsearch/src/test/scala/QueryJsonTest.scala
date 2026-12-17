package dev.coilix.elasticsearch

import dev.coilix.entity.Cursor
import dev.coilix.entity.FieldValue
import dev.coilix.entity.Query
import dev.coilix.entity.Sort
import dev.coilix.entity.SortOrder
import io.circe.Json
import io.circe.parser.parse
import java.time.Instant
import munit.FunSuite

final class QueryJsonTest extends FunSuite {

  private def json(text: String): Json = parse(text).fold(error => fail(error.getMessage), identity)

  test("writes the leaf queries of the DSL") {
    val cases = List(
      Query.All                                                              -> """{"match_all": {}}""",
      Query.Term("status", FieldValue.Text("open"))                          -> """{"term": {"status": "open"}}""",
      Query.Terms("parcels", List(FieldValue.Whole(1), FieldValue.Whole(2))) -> """{"terms": {"parcels": [1, 2]}}""",
      Query.Exists("depot")                                                  -> """{"exists": {"field": "depot"}}""",
      Query.Prefix("depot", "war")                                           -> """{"prefix": {"depot": "war"}}""",
      Query.Wildcard("depot", "w*w")                                         -> """{"wildcard": {"depot": "w*w"}}""",
      Query.Match("note", "fragile box")                                     -> """{"match": {"note": "fragile box"}}""",
      Query.MatchPhrase("note", "fragile box")                               -> """{"match_phrase": {"note": "fragile box"}}""",
      Query.Ids(List("a", "b"))                                              -> """{"ids": {"values": ["a", "b"]}}""",
      Query.Nested("lines", Query.Term("lines.sku", FieldValue.Text("x")))   ->
        """{"nested": {"path": "lines", "query": {"term": {"lines.sku": "x"}}}}"""
    )
    cases.foreach((query, expected) => assertEquals(QueryJson.query(query), json(expected), query.toString))
  }

  test("writes the given bounds of a range, times as ISO text and decimals and flags as they are") {
    val bounds = Query.Bounds(
      greaterThan = None,
      atLeast     = Some(FieldValue.Time(Instant.parse("2026-12-01T00:00:00Z"))),
      lessThan    = Some(FieldValue.Decimal(BigDecimal("2.5"))),
      atMost      = None
    )
    assertEquals(
      QueryJson.query(Query.Range("placedAt", bounds)),
      json("""{"range": {"placedAt": {"gte": "2026-12-01T00:00:00Z", "lt": 2.5}}}""")
    )
    assertEquals(QueryJson.valueOf(FieldValue.Flag(true)), Json.True)
  }

  test("writes only the non-empty clauses of a bool query, with its minimum of should") {
    val bool = Query.Bool(
      must               = List(Query.Exists("a")),
      filter             = Nil,
      should             = List(Query.Exists("b"), Query.Exists("c")),
      mustNot            = Nil,
      minimumShouldMatch = Some(1)
    )
    assertEquals(
      QueryJson.query(bool),
      json("""{"bool": {"must": [{"exists": {"field": "a"}}],
                        "should": [{"exists": {"field": "b"}}, {"exists": {"field": "c"}}],
                        "minimum_should_match": 1}}""")
    )
  }

  test("parses a native query, and matches nothing when it is not JSON") {
    assertEquals(QueryJson.query(Query.Native("""{"term": {"a": 1}}""")), json("""{"term": {"a": 1}}"""))
    assertEquals(QueryJson.query(Query.Native("not json")), json("""{"match_none": {}}"""))
  }

  test("writes sorts in their order") {
    assertEquals(
      QueryJson.sorts(List(Sort("placedAt", SortOrder.Descending), Sort.byId)),
      json("""[{"placedAt": {"order": "desc"}}, {"document.id": {"order": "asc"}}]""")
    )
  }

  test("reads back the sort values of its cursors and rejects other cursors") {
    val values = json("""[1765584000000, "ab-c"]""")
    assertEquals(QueryJson.valuesOf(QueryJson.cursorOf(values)), Some(values))
    assertEquals(QueryJson.valuesOf(Cursor("%%%")), None)
    assertEquals(QueryJson.valuesOf(QueryJson.cursorOf(json("""{"a": 1}"""))), None)
  }
}
