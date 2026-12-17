package dev.coilix.entity

import dev.coilix.entity.garage.OrderStatus
import dev.coilix.entity.garage.ServiceOrder
import java.time.Instant
import munit.FunSuite

final class QueryTest extends FunSuite {

  test("compares fields with values of their type") {
    assertEquals(ServiceOrder.status === OrderStatus.Open, Query.Term("status", FieldValue.Text("Open")))
    assertEquals(
      ServiceOrder.placedAt >= Instant.EPOCH,
      Query.Range("placedAt", Query.Bounds(atLeast = Some(FieldValue.Time(Instant.EPOCH))))
    )
    assertEquals(
      ServiceOrder.workshop.in(List("a", "b")),
      Query.Terms("workshop", List(FieldValue.Text("a"), FieldValue.Text("b")))
    )
  }

  test("takes plain values where field values are expected") {
    val placedAt = Instant.parse("2026-12-11T10:00:00Z")
    assertEquals(Query.Term("status", "Open"), Query.Term("status", FieldValue.Text("Open")))
    assertEquals(Query.Term("count", 3), Query.Term("count", FieldValue.Whole(3L)))
    assertEquals(Query.Term("paid", true), Query.Term("paid", FieldValue.Flag(true)))
    assertEquals(Query.Term("status", OrderStatus.Open), Query.Term("status", FieldValue.Text("Open")))
    assertEquals(Query.Term("placedAt", placedAt), Query.Term("placedAt", FieldValue.Time(placedAt)))
  }

  test("combines queries") {
    val open  = ServiceOrder.status === OrderStatus.Open
    val north = ServiceOrder.workshop === "north"
    assertEquals(open && north, Query.Bool(filter = List(open, north)))
    assertEquals(open || north, Query.Bool(should = List(open, north), minimumShouldMatch = Some(1)))
    assertEquals(!open, Query.Bool(mustNot = List(open)))
    assertEquals(ServiceOrder.status =!= OrderStatus.Open, Query.Bool(mustNot = List(open)))
    assertEquals(Query.allOf(Nil), Query.All)
  }

  test("ends every order with the identifier of documents") {
    assertEquals(Sort.withIdLast(Nil), List(Sort.byId))
    assertEquals(Sort.withIdLast(List(ServiceOrder.status.descending)), List(Sort("status", SortOrder.Descending), Sort.byId))
    assertEquals(Sort.withIdLast(List(Sort(Sort.IdField, SortOrder.Descending))), List(Sort(Sort.IdField, SortOrder.Descending)))
  }

  test("reads pages from the start, after a cursor or from an offset") {
    assertEquals(Search().page, Page.First(20, None))
    assertEquals(Page.after(Cursor("c"), 5), Page.First(5, Some(Cursor("c"))))
    assertEquals(Page.offset(40, 20), Page.Offset(40, 20))
  }
}
