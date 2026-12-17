package dev.coilix.elasticsearch

import dev.coilix.entity.Analyzer
import dev.coilix.entity.DateFormat
import dev.coilix.entity.DocumentField
import dev.coilix.entity.FieldKind
import dev.coilix.entity.FieldMapping
import dev.coilix.entity.FieldSetting
import dev.coilix.entity.IgnoreAbove
import dev.coilix.entity.Text
import io.circe.Json
import io.circe.parser.parse
import java.time.Instant
import munit.FunSuite

final class MappingsTest extends FunSuite {

  private case class Reading(
    @DateFormat(DateFormat.EpochMillis) takenAt:                               Long,
    @DateFormat("yyyy-MM-dd HH:mm") shift:                                     String,
    @DateFormat(DateFormat.StrictDateTime, DateFormat.EpochMillis) receivedAt: Instant,
    @Text @Analyzer(Analyzer.English) summary:                                 String,
    @Text @Analyzer("polish") note:                                            String,
    @IgnoreAbove(512) url:                                                     String,
    @FieldMapping("""{"null_value": "NONE"}""") code:                          Option[String]
  )

  test("reads the settings of fields from their annotations, and makes a text or a number with a date format a date") {
    assertEquals(
      ElasticsearchDocument.fieldsOf[Reading],
      List(
        DocumentField("takenAt", FieldKind.Date, settings    = List(FieldSetting.DateFormat("epoch_millis"))),
        DocumentField("shift", FieldKind.Date, settings      = List(FieldSetting.DateFormat("yyyy-MM-dd HH:mm"))),
        DocumentField("receivedAt", FieldKind.Date, settings = List(FieldSetting.DateFormat("strict_date_time||epoch_millis"))),
        DocumentField("summary", FieldKind.Text, settings    = List(FieldSetting.Analyzer("english"))),
        DocumentField("note", FieldKind.Text, settings       = List(FieldSetting.Analyzer("polish"))),
        DocumentField("url", FieldKind.Keyword, settings     = List(FieldSetting.IgnoreAbove(512))),
        DocumentField("code", FieldKind.Keyword, settings    = List(FieldSetting.Native("""{"null_value": "NONE"}""")))
      )
    )
  }

  test("writes a strict mapping with the settings of the fields") {
    val expected = parse("""{
      "dynamic": "strict",
      "properties": {
        "takenAt": { "type": "date", "format": "epoch_millis" },
        "shift": { "type": "date", "format": "yyyy-MM-dd HH:mm" },
        "receivedAt": { "type": "date", "format": "strict_date_time||epoch_millis" },
        "summary": { "type": "text", "fields": { "keyword": { "type": "keyword", "ignore_above": 256 } }, "analyzer": "english" },
        "note": { "type": "text", "fields": { "keyword": { "type": "keyword", "ignore_above": 256 } }, "analyzer": "polish" },
        "url": { "type": "keyword", "ignore_above": 512 },
        "code": { "type": "keyword", "null_value": "NONE" }
      }
    }""")
    assertEquals(Right(Mappings.mapping(ElasticsearchDocument.fieldsOf[Reading])), expected)
  }

  test("maps nested objects, fields that are not indexed and the fields of the framework") {
    val fields     = Mappings.fieldsOf(
      List(
        DocumentField("lines", FieldKind.Nested, fields  = List(DocumentField("sku", FieldKind.Keyword))),
        DocumentField("note", FieldKind.Keyword, indexed = false)
      )
    )
    val shapes     = Mappings.shapes(fields)
    assertEquals(shapes.get("lines").map(_.kind), Some("nested"))
    assertEquals(shapes.get("lines.sku").map(_.kind), Some("keyword"))
    assertEquals(shapes.get("document.access.path").map(_.kind), Some("keyword"))
    assertEquals(shapes.get("document").map(_.kind), Some("object"))
    assertEquals(
      Mappings.property(fields(1)),
      Json.obj("type" -> Json.fromString("keyword"), "index" -> Json.False)
    )
    val properties = Mappings.mapping(fields).hcursor.downField("properties").focus.flatMap(_.asObject)
    assertEquals(properties.map(FieldShape.allOf(_)), Some(shapes))
  }
}
