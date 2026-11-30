package dev.coilix.web

/**
 * The path of an endpoint with its variables, such as `/vehicles/{vin}`.
 *
 * @param segments
 *   the segments of the path
 */
case class PathTemplate(segments: List[PathSegment]) {

  /** The names of the variables, in order. */
  def variables: List[String] =
    segments.collect { case PathSegment.Variable(name) => name }

  /** The values of the variables when the path matches this template. */
  def matches(path: String): Option[Map[String, String]] = {
    val parts = PathTemplate.split(path)
    Option.when(parts.size == segments.size)(segments.zip(parts)).flatMap(matched)
  }

  private def matched(pairs: List[(PathSegment, String)]): Option[Map[String, String]] =
    pairs.foldLeft(Option(Map.empty[String, String])) { (found, pair) =>
      found.flatMap(values =>
        pair match {
          case (PathSegment.Literal(text), part)  => Option.when(text == part)(values)
          case (PathSegment.Variable(name), part) => Some(values.updated(name, PathTemplate.decoded(part)))
        }
      )
    }

  /** The template as written, such as `/vehicles/{vin}`. */
  override def toString: String = segments.map(_.toString).mkString("/", "/", "")
}

/** Parsing templates. */
object PathTemplate {

  /** The template of the path of an endpoint after the path of its trait. */
  def of(prefix: String, path: String): PathTemplate =
    PathTemplate((split(prefix) ++ split(path)).map(segmentOf))

  private def segmentOf(part: String): PathSegment =
    if (part.startsWith("{") && part.endsWith("}")) PathSegment.Variable(part.drop(1).dropRight(1)) else PathSegment.Literal(part)

  private def split(path: String): List[String] = path.split('/').toList.filter(_.nonEmpty)

  private def decoded(part: String): String = java.net.URLDecoder.decode(part, java.nio.charset.StandardCharsets.UTF_8)
}
