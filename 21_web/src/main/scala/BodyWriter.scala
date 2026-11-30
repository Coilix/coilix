package dev.coilix.web

import java.nio.charset.StandardCharsets
import scala.annotation.implicitNotFound

/**
 * Writes the body of a response of type `A` in its media type; the JSON module brings writers for its types.
 *
 * @tparam A
 *   the type of the body
 */
@implicitNotFound("No BodyWriter for ${A}: give it a writer, for example from the JSON module, to send it in a response")
trait BodyWriter[A] {

  /** The media type of the body, such as `application/json`. */
  def mediaType: String

  /** The bytes of the body. */
  def write(value: A): Array[Byte]
}

/** The writers of plain types. */
object BodyWriter {

  /** Text as `text/plain` in UTF-8. */
  given text: BodyWriter[String] with {
    override def mediaType: String = "text/plain; charset=utf-8"

    override def write(value: String): Array[Byte] = value.getBytes(StandardCharsets.UTF_8)
  }

  /** Bytes as `application/octet-stream`. */
  given bytes: BodyWriter[IArray[Byte]] with {
    override def mediaType: String = "application/octet-stream"

    override def write(value: IArray[Byte]): Array[Byte] = IArray.genericWrapArray(value).toArray
  }

  /** The writer of responses without a body, which is never called. */
  given none: BodyWriter[Nothing] with {
    override def mediaType: String = "application/octet-stream"

    override def write(value: Nothing): Array[Byte] = Array.emptyByteArray
  }
}
