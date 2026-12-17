package dev.coilix.entity

import scala.annotation.StaticAnnotation

/**
 * Adds settings of the store to the mapping of a field as they are, a JSON object, for what the other annotations do not
 * cover; they win over the settings the field would have:
 *
 * ```scala
 * case class Part(@FieldMapping("""{"null_value": "NONE"}""") code: Option[String])
 * ```
 */
final class FieldMapping(json: String) extends StaticAnnotation
