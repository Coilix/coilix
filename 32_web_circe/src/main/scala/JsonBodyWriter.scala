package dev.coilix.web.circe

import dev.coilix.web.BodyWriter
import io.circe.Encoder
import java.nio.charset.StandardCharsets

/**
 * Writes a body as compact JSON in UTF-8 with a circe encoder, as `application/json`.
 *
 * @param encoder
 *   writes the value as JSON
 */
case class JsonBodyWriter[A](encoder: Encoder[A]) extends BodyWriter[A] {

  override def mediaType: String = JsonBodyWriter.MediaType

  override def write(value: A): Array[Byte] = encoder(value).noSpaces.getBytes(StandardCharsets.UTF_8)
}

/** The media type of JSON bodies. */
object JsonBodyWriter {

  /** `application/json`, which is always UTF-8. */
  val MediaType: String = "application/json"
}
