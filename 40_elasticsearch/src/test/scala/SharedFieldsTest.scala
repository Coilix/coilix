package dev.coilix.elasticsearch

import dev.coilix.elasticsearch.shipping.Carrier
import dev.coilix.elasticsearch.shipping.Pickup
import dev.coilix.elasticsearch.shipping.Routed
import dev.coilix.elasticsearch.shipping.Shipment
import dev.coilix.entity.FieldValue
import dev.coilix.entity.Query
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.Sort
import dev.coilix.entity.SortOrder
import munit.FunSuite

final class SharedFieldsTest extends FunSuite {

  private val routed = List(Shipment, Pickup)

  test("lets a search use the fields of a common trait and of the framework") {
    val search = Search(
      Routed.depot === "warsaw" && Query.Range("document.createdAt", Query.Bounds()) && Query.Ids(List("p-1")),
      List(Sort("document.modifiedAt", SortOrder.Descending), Sort("_score", SortOrder.Descending))
    )
    assertEquals(SharedFields.unshared(routed, search), None)
  }

  test("names the types that lack a field of the query, also inside a boolean query") {
    val search = Search(Query.not(Query.Term("trucks", FieldValue.Whole(3))) || Routed.depot === "warsaw")
    assertEquals(
      SharedFields.unshared(List(Shipment, Carrier, Pickup), search),
      Some(RepositoryError.FieldNotShared("trucks", List("shipment", "pickup")))
    )
  }

  test("names every type when they map a field differently") {
    val search = Search(sort = List(Sort("parcels", SortOrder.Ascending)))
    assertEquals(SharedFields.unshared(routed, search), Some(RepositoryError.FieldNotShared("parcels", List("shipment", "pickup"))))
  }

  test("finds a field inside the multi-fields of a text field, and leaves native queries unchecked") {
    val shapes = Mappings.shapes(Mappings.fieldsOf(Pickup.document.fields))
    assertEquals(SharedFields.shapeAt(shapes, "note.keyword").flatMap(_.get("type")).flatMap(_.asString), Some("keyword"))
    assertEquals(SharedFields.shapeAt(shapes, "depot.keyword"), None)
    assertEquals(SharedFields.unshared(routed, Search(Query.Native("""{"term": {"trucks": 3}}"""))), None)
  }

  test("finds the alias that owns the index of a hit, the longest when one alias starts another") {
    val aliases = List("t-order", "t-order-line")
    assertEquals(
      List("t-order-v1", "t-order-2026-12", "t-order-line-v1", "t-order", "t-invoice-v1").map(IndexOwner.of(aliases, _)),
      List(Some("t-order"), Some("t-order"), Some("t-order-line"), Some("t-order"), None)
    )
  }
}
