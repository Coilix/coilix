package dev.coilix.elasticsearch

import io.circe.Json
import io.circe.JsonObject

/**
 * The mapping of one field without the fields inside it: its type and parameters, those at their defaults left out, so that
 * a mapping read from Elasticsearch and one made from an entity type compare equal when they mean the same.
 */
case class FieldShape(parameters: Map[String, Json]) {

  /** The type of the field; `object` for an object, which Elasticsearch writes without a type. */
  def kind: String = parameters.get("type").flatMap(_.asString).getOrElse(FieldShape.ObjectType)

  /** The parameters that Elasticsearch does not change in an existing index; only a reindex changes them. */
  def fixed: Map[String, Json] = parameters.filter((name, _) => FieldShape.fixedParameters(name))

  /** The parameters that a new mapping changes in an existing index. */
  def updatable: Map[String, Json] = parameters.filterNot((name, _) => FieldShape.fixedParameters(name))
}

/** Reads the shapes of fields from properties of a mapping. */
object FieldShape {

  /** The type Elasticsearch gives an object field written without one. */
  val ObjectType: String = "object"

  /** The parameters of a field that a mapping put on an existing index cannot change. */
  val fixedParameters: Set[String] =
    Set(
      "type",
      "index",
      "analyzer",
      "normalizer",
      "format",
      "doc_values",
      "store",
      "null_value",
      "index_options",
      "enabled",
      "similarity",
      "term_vector"
    )

  private val defaults: Map[String, Json] =
    Map("index" -> Json.True, "doc_values" -> Json.True, "store" -> Json.False, "enabled" -> Json.True)

  /** The shape of the field with the property `property`. */
  def of(property: JsonObject): FieldShape = {
    val parameters = property.toMap.removed("properties").filterNot((name, value) => defaults.get(name).contains(value))
    FieldShape(parameters.updated("type", parameters.getOrElse("type", Json.fromString(ObjectType))))
  }

  /** The shapes of the fields of `properties` by path, such as `lines.sku`, objects included. */
  def allOf(properties: JsonObject, prefix: String = ""): Map[String, FieldShape] =
    properties.toList.flatMap { (name, json) =>
      val path     = s"$prefix$name"
      val property = json.asObject.getOrElse(JsonObject.empty)
      val inside   = property("properties").flatMap(_.asObject)
      (path -> of(property)) :: inside.fold(List.empty[(String, FieldShape)])(allOf(_, s"$path.").toList)
    }.toMap
}
