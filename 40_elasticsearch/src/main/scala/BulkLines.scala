package dev.coilix.elasticsearch

import io.circe.Json
import java.nio.charset.StandardCharsets

/** The two lines of a document of a bulk request and its size. */
case class BulkLines[E](operation: BulkOperation[E], action: Json, source: Json) {

  /** The bytes of both lines. */
  def bytes: Long = (utf8(action) + utf8(source) + 2).toLong

  private def utf8(line: Json): Int = line.noSpaces.getBytes(StandardCharsets.UTF_8).length
}
