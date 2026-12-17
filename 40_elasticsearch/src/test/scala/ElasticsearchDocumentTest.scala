package dev.coilix.elasticsearch

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.Identifier
import dev.coilix.entity.DocumentField
import dev.coilix.entity.FieldKind
import dev.coilix.entity.Flattened
import dev.coilix.entity.NotIndexed
import dev.coilix.entity.Text
import dev.coilix.json.JsonObject
import java.time.Instant
import munit.FunSuite

final class ElasticsearchDocumentTest extends FunSuite {

  @ValueType
  private case class Tag(value: String)

  @ValueType
  private case class PartId(value: String) extends Identifier

  private enum Status {
    case Open
    case Closed
  }

  private case class Line(sku: String, quantity: Int, price: BigDecimal) derives JsonObject

  private case class Address(city: String, zip: Option[String]) derives JsonObject

  private case class Order(
    id:                 PartId,
    status:             Status,
    @Text description:  String,
    @NotIndexed note:   Option[String],
    tags:               List[Tag],
    lines:              List[Line],
    @Flattened history: List[Address],
    address:            Address,
    placedAt:           Instant,
    paid:               Boolean,
    attributes:         Map[String, String]
  ) derives JsonObject

  private val document = ElasticsearchDocument.derived[Order]

  test("describes the fields of an entity from its type") {
    val address = List(DocumentField("city", FieldKind.Keyword), DocumentField("zip", FieldKind.Keyword))
    assertEquals(
      document.fields,
      List(
        DocumentField("id", FieldKind.Keyword),
        DocumentField("status", FieldKind.Keyword),
        DocumentField("description", FieldKind.Text),
        DocumentField("note", FieldKind.Keyword, indexed  = false),
        DocumentField("tags", FieldKind.Keyword),
        DocumentField(
          "lines",
          FieldKind.Nested,
          fields                                          = List(
            DocumentField("sku", FieldKind.Keyword),
            DocumentField("quantity", FieldKind.Whole),
            DocumentField("price", FieldKind.Decimal)
          )
        ),
        DocumentField("history", FieldKind.Object, fields = address),
        DocumentField("address", FieldKind.Object, fields = address),
        DocumentField("placedAt", FieldKind.Date),
        DocumentField("paid", FieldKind.Flag),
        DocumentField("attributes", FieldKind.Flattened)
      )
    )
  }

  test("writes and reads the entity with its JSON handle") {
    val order = Order(
      PartId("p-1"),
      Status.Open,
      "Brake pads",
      None,
      List(Tag("urgent")),
      List(Line("A-1", 2, BigDecimal("9.99"))),
      Nil,
      Address("Gdynia", Some("81-001")),
      Instant.parse("2026-12-11T10:00:00Z"),
      paid = false,
      Map("colour" -> "red")
    )
    assertEquals(document.read(document.write(order)), Right(order))
    assert(document.read("""{"id":1}""").isLeft)
  }
}
