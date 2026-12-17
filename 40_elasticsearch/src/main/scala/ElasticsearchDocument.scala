package dev.coilix.elasticsearch

import dev.coilix.entity.DocumentField
import dev.coilix.entity.EntityDocument
import dev.coilix.json.JsonObject
import io.circe.Json
import io.circe.parser.parse

/**
 * An [[dev.coilix.entity.EntityDocument]] written with the JSON handle of the entity and described by its fields, read from
 * its type at compile time:
 *
 *   - texts are keywords, compared as a whole, or texts searched by words with [[dev.coilix.entity.Text]];
 *   - numbers, `Boolean`, dates and times are of their kind, identifiers and enums without parameters are keywords, and a
 *     `@ValueType` is the kind of its field;
 *   - a case class is an object of its fields; a list of case classes is nested, or an object with
 *     [[dev.coilix.entity.Flattened]]; a list of values is the kind of its values; a map is flattened;
 *   - [[dev.coilix.entity.NotIndexed]] keeps a field that queries do not compare.
 *
 * ```scala
 * object Order extends EntityType[Order, OrderId](OrderId) {
 *   override lazy val document: EntityDocument[Order] = ElasticsearchDocument.derived[Order]
 * }
 * ```
 *
 * A field renamed by the shape of the handle keeps its name in the description, so a shaped entity gives its fields with
 * [[dev.coilix.elasticsearch.ElasticsearchDocument.withFields]].
 */
case class ElasticsearchDocument[E](json: JsonObject[E], fields: List[DocumentField]) extends EntityDocument[E] {

  override def write(entity: E): String = json(entity).noSpaces

  override def read(text: String): Either[String, E] =
    parse(text).flatMap(json.decodeJson).left.map(_.getMessage)

  /** The JSON object of `entity`. */
  def toJson(entity: E): Json = json(entity)

  /** The entity of a JSON object, or why it cannot be read. */
  def fromJson(value: Json): Either[String, E] = json.decodeJson(value).left.map(_.getMessage)

  /** The same document with other fields, for an entity whose JSON differs from its fields. */
  def withFields(changed: List[DocumentField]): ElasticsearchDocument[E] = copy(fields = changed)
}

/** Derivation of documents. */
object ElasticsearchDocument {

  /** The document of the case class `E`, written with its JSON handle. */
  inline def derived[E](using json: JsonObject[E]): ElasticsearchDocument[E] =
    ElasticsearchDocument(json, fieldsOf[E])

  /** The fields of the case class `E`, read from its type. */
  inline def fieldsOf[E]: List[DocumentField] = ${ DocumentFieldsMacro.fields[E] }
}
