package dev.coilix.elasticsearch

import io.circe.Json

/** The body of a [[dev.coilix.elasticsearch.RestRequest]]. */
enum RestBody {

  /** One JSON document. */
  case Document(json: Json)

  /** JSON lines, as a bulk request needs them. */
  case Lines(lines: List[Json])

  /** The body as text and its content type. */
  def rendered: (String, String) =
    this match {
      case Document(json) => (json.noSpaces, "application/json")
      case Lines(lines)   => (lines.map(_.noSpaces).mkString("", "\n", "\n"), "application/x-ndjson")
    }
}
