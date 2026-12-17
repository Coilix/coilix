package dev.coilix.elasticsearch

import dev.coilix.entity.DocumentField
import dev.coilix.entity.FieldKind
import dev.coilix.entity.FieldSetting
import io.circe.parser.parse
import munit.FunSuite

final class MappingDifferenceTest extends FunSuite {

  private val fields: List[DocumentField] =
    List(
      DocumentField("note", FieldKind.Keyword, indexed = false),
      DocumentField("url", FieldKind.Keyword, settings = List(FieldSetting.IgnoreAbove(512))),
      DocumentField("lines", FieldKind.Nested, fields  = List(DocumentField("sku", FieldKind.Keyword)))
    )

  private def differenceFrom(actual: String): MappingDifference = {
    val properties = parse(actual).toOption.flatMap(_.asObject).getOrElse(fail(s"Not a JSON object: $actual"))
    MappingDifference.of(Mappings.shapes(fields), List(FieldShape.allOf(properties)))
  }

  test("finds nothing to do when the indexes hold the mapping, defaults written or not") {
    val difference = differenceFrom("""{
      "note":  {"type": "keyword", "index": false, "doc_values": true},
      "url":   {"type": "keyword", "ignore_above": 512},
      "lines": {"type": "nested", "dynamic": "strict", "properties": {"sku": {"type": "keyword", "index": true}}}
    }""")
    assertEquals(difference, MappingDifference(Nil, Nil, Nil))
    assert(difference.current)
  }

  test("reports missing fields and changed updatable settings, which a new mapping adds") {
    val difference = differenceFrom("""{
      "note":  {"type": "keyword", "index": false},
      "url":   {"type": "keyword", "ignore_above": 256},
      "lines": {"type": "nested", "dynamic": "strict", "properties": {}}
    }""")
    assertEquals(difference, MappingDifference(missing = List("lines.sku"), changed = List("url"), conflicts = Nil))
  }

  test("reports a changed type or a setting an existing index keeps as a conflict, with the values found and expected") {
    val difference = differenceFrom("""{
      "note":  {"type": "keyword"},
      "url":   {"type": "text", "ignore_above": 512},
      "lines": {"dynamic": "strict", "properties": {"sku": {"type": "keyword"}}}
    }""")
    assertEquals(
      difference.conflicts.map(_.describe),
      List("lines.type: object -> nested", "note.index: default -> false", "url.type: text -> keyword")
    )
  }
}
