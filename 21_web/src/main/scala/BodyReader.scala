package dev.coilix.web

import java.nio.charset.StandardCharsets
import scala.annotation.implicitNotFound

/**
 * Reads the body of a request into type `A`; the JSON module brings readers for its types.
 *
 * @tparam A
 *   the type of the body
 */
@implicitNotFound("No BodyReader for ${A}: give it a reader, for example from the JSON module, to take it as a @Body")
trait BodyReader[A] {

  /** The value of the body, or why it cannot be read, for a `400` answer. */
  def read(bytes: Array[Byte]): Either[String, A]
}

/** The readers of plain types. */
object BodyReader {

  /** Text in UTF-8. */
  given text: BodyReader[String] with {
    override def read(bytes: Array[Byte]): Either[String, String] = Right(String(bytes, StandardCharsets.UTF_8))
  }

  /** The bytes as they are. */
  given bytes: BodyReader[IArray[Byte]] with {
    override def read(bytes: Array[Byte]): Either[String, IArray[Byte]] = Right(IArray.from(bytes))
  }
}
