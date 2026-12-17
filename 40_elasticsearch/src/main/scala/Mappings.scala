package dev.coilix.elasticsearch

import dev.coilix.entity.DocumentField
import dev.coilix.entity.FieldKind
import dev.coilix.entity.FieldSetting
import io.circe.Json
import io.circe.JsonObject
import io.circe.parser.parse

/**
 * The mappings of Elasticsearch for the fields of documents. Each entity has its fields at the top of `_source` and the fields
 * of the framework under `document`; the mapping is strict, so a field outside it is rejected instead of being guessed.
 */
object Mappings {

  /** The fields that the framework keeps under `document`. */
  val documentFields: List[DocumentField] =
    List(
      DocumentField("id", FieldKind.Keyword),
      DocumentField("createdAt", FieldKind.Date),
      DocumentField("createdBy", FieldKind.Keyword),
      DocumentField("modifiedAt", FieldKind.Date),
      DocumentField("modifiedBy", FieldKind.Keyword),
      DocumentField(
        "access",
        FieldKind.Object,
        fields = List(
          DocumentField("owner", FieldKind.Keyword),
          DocumentField("path", FieldKind.Keyword),
          DocumentField("participants", FieldKind.Keyword),
          DocumentField("participantPaths", FieldKind.Keyword)
        )
      )
    )

  /** The fields of a document of an entity with `fields`, with the fields of the framework under `document`. */
  def fieldsOf(fields: List[DocumentField]): List[DocumentField] =
    fields :+ DocumentField("document", FieldKind.Object, fields = documentFields)

  /** The strict mapping of `fields`. */
  def mapping(fields: List[DocumentField]): Json =
    Json.obj("dynamic" -> Json.fromString("strict"), "properties" -> properties(fields))

  /** The properties of `fields`. */
  def properties(fields: List[DocumentField]): Json =
    Json.fromJsonObject(JsonObject.fromIterable(fields.map(field => field.name -> property(field))))

  /** The property of one field. */
  def property(field: DocumentField): Json =
    field.kind match {
      case FieldKind.Object | FieldKind.Nested => objectProperty(field)
      case _                                   => scalarProperty(field)
    }

  /** The type of Elasticsearch of a kind of field. */
  def typeOf(kind: FieldKind): String =
    kind match {
      case FieldKind.Keyword   => "keyword"
      case FieldKind.Text      => "text"
      case FieldKind.Whole     => "long"
      case FieldKind.Decimal   => "double"
      case FieldKind.Flag      => "boolean"
      case FieldKind.Date      => "date"
      case FieldKind.Object    => "object"
      case FieldKind.Nested    => "nested"
      case FieldKind.Flattened => "flattened"
    }

  /** The shapes of the fields of the mapping of `fields` by path, such as `lines.sku`, objects included. */
  def shapes(fields: List[DocumentField]): Map[String, FieldShape] =
    FieldShape.allOf(JsonObject.fromIterable(fields.map(field => field.name -> property(field))))

  private def objectProperty(field: DocumentField): Json = {
    val kind = if (field.kind == FieldKind.Nested) List("type" -> Json.fromString("nested")) else Nil
    withSettings(
      Json.fromFields(kind ++ List("dynamic" -> Json.fromString("strict"), "properties" -> properties(field.fields))),
      field.settings
    )
  }

  private def scalarProperty(field: DocumentField): Json = {
    val text    = if (field.kind == FieldKind.Text) List("fields" -> keywordField) else Nil
    val ignored = if (field.indexed) Nil else List("index" -> Json.False)
    withSettings(
      Json.fromFields(("type" -> Json.fromString(typeOf(field.kind))) :: text ++ ignoredFor(field.kind, ignored)),
      field.settings
    )
  }

  private def withSettings(property: Json, settings: List[FieldSetting]): Json =
    settings.foldLeft(property)((json, setting) => json.deepMerge(settingJson(setting)))

  private def settingJson(setting: FieldSetting): Json =
    setting match {
      case FieldSetting.DateFormat(pattern) => Json.obj("format" -> Json.fromString(pattern))
      case FieldSetting.Analyzer(name)      => Json.obj("analyzer" -> Json.fromString(name))
      case FieldSetting.IgnoreAbove(length) => Json.obj("ignore_above" -> Json.fromInt(length))
      case FieldSetting.Native(json)        => parse(json).toOption.filter(_.isObject).getOrElse(Json.obj())
    }

  private def ignoredFor(kind: FieldKind, ignored: List[(String, Json)]): List[(String, Json)] =
    if (kind == FieldKind.Flattened) Nil else ignored

  private val keywordField: Json =
    Json.obj("keyword" -> Json.obj("type" -> Json.fromString("keyword"), "ignore_above" -> Json.fromInt(256)))
}
