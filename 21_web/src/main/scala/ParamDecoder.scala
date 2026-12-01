package dev.coilix.web

import java.util.UUID
import scala.annotation.implicitNotFound
import scala.util.Try

/**
 * Decodes a path variable, a query parameter or a header into type `A`; another type maps a given decoder:
 *
 * ```scala
 * given ParamDecoder[OrderId] = ParamDecoder[String].map(OrderId(_))
 * ```
 *
 * @tparam A
 *   the type of the parameter
 */
@implicitNotFound(
  "No ParamDecoder for ${A}: give it a decoder, for example ParamDecoder[String].map(...), to take it from a request"
)
trait ParamDecoder[A] {

  /** The value, or why the text is not one, for a `400` answer. */
  def decode(value: String): Either[String, A]

  /** A decoder of `B` from the values of this one. */
  def map[B](change: A => B): ParamDecoder[B] = emap(value => Right(change(value)))

  /** A decoder of `B` from the values of this one that may refuse them. */
  def emap[B](change: A => Either[String, B]): ParamDecoder[B] = {
    val self = this
    new ParamDecoder[B] {
      override def decode(value: String): Either[String, B] = self.decode(value).flatMap(change)
    }
  }
}

/** The decoders of plain types. */
object ParamDecoder {

  /** The given decoder of `A`. */
  def apply[A](using decoder: ParamDecoder[A]): ParamDecoder[A] = decoder

  /** A decoder that parses with the function and refuses with the expected kind of value. */
  def parsing[A](expected: String)(parse: String => A): ParamDecoder[A] =
    new ParamDecoder[A] {
      override def decode(value: String): Either[String, A] =
        Try(parse(value)).toOption.toRight(s"'$value' is not $expected")
    }

  /** The text as it is. */
  given text: ParamDecoder[String] = parsing("text")(identity)

  /** A whole number. */
  given int: ParamDecoder[Int] = parsing("a whole number")(_.toInt)

  /** A long whole number. */
  given long: ParamDecoder[Long] = parsing("a whole number")(_.toLong)

  /** A number. */
  given double: ParamDecoder[Double] = parsing("a number")(_.toDouble)

  /** `true` or `false`. */
  given boolean: ParamDecoder[Boolean] = parsing("true or false")(_.toBoolean)

  /** A UUID. */
  given uuid: ParamDecoder[UUID] = parsing("a UUID")(UUID.fromString)
}
