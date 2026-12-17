package dev.coilix.elasticsearch

import io.circe.Json

/**
 * A parameter of a field whose value in the indexes differs from the mapping of the entity type, and which only a reindex
 * changes; `None` stands for the default of Elasticsearch.
 */
case class FieldConflict(path: String, parameter: String, expected: Option[String], actual: Option[String]) {

  /** The conflict as text, such as `note.index: false -> default`. */
  def describe: String =
    s"$path.$parameter: ${actual.getOrElse(FieldConflict.Default)} -> ${expected.getOrElse(FieldConflict.Default)}"
}

/** Finds conflicts between the shapes of a field. */
object FieldConflict {

  private val Default: String = "default"

  /** The fixed parameters of the field at `path` that differ between `expected` and `actual`. */
  def between(path: String, expected: FieldShape, actual: FieldShape): List[FieldConflict] =
    (expected.fixed.keySet ++ actual.fixed.keySet).toList.sorted.flatMap { parameter =>
      val wanted = expected.fixed.get(parameter)
      val found  = actual.fixed.get(parameter)
      Option.when(wanted != found)(FieldConflict(path, parameter, wanted.map(text), found.map(text)))
    }

  private def text(json: Json): String =
    json.asString.getOrElse(json.noSpaces)
}
