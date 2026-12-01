package dev.coilix.web.circe

import dev.coilix.web.BodyReader
import io.circe.Decoder
import io.circe.DecodingFailure
import io.circe.Error
import io.circe.ParsingFailure
import io.circe.jawn.decodeByteArray

/**
 * Reads a JSON body with a circe decoder; a body that is not JSON or does not fit the type is rejected with the reason and
 * the path of the field, such as `Missing required field at .owner.name`, which the endpoint answers with `400`.
 *
 * @param decoder
 *   reads the value from the parsed JSON
 */
case class JsonBodyReader[A](decoder: Decoder[A]) extends BodyReader[A] {

  override def read(bytes: Array[Byte]): Either[String, A] =
    decodeByteArray(bytes)(using decoder).left.map(JsonBodyReader.reasonOf)
}

/** The reasons of rejected JSON bodies. */
object JsonBodyReader {

  /** Why a body was rejected: the parser's message for text that is not JSON, and the message with the path otherwise. */
  def reasonOf(error: Error): String =
    error match {
      case parsing:  ParsingFailure  => s"Not valid JSON: ${parsing.message}"
      case decoding: DecodingFailure => s"${decoding.message} at ${decoding.pathToRootString.getOrElse("the root")}"
    }
}
