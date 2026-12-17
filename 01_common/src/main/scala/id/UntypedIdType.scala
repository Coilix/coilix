package dev.coilix.common
package id

import cats.effect.IO

/**
 * The companion of an identifier without a type, for things that are not objects of a type, such as requests or messages.
 * Its new identifiers are the 22 characters of the core of a time-ordered identifier, unique and sorting in the order they
 * were made; identifiers from outside, such as a header, keep their own text.
 *
 * ```scala
 * case class RequestId(value: String) extends AnyVal with Identifier
 *
 * object RequestId extends UntypedIdType[RequestId]
 * ```
 *
 * @tparam I
 *   the identifier
 */
abstract class UntypedIdType[I <: Identifier] {

  /** The identifier with the text `value`. */
  def apply(value: String): I

  /** The generator of new identifiers. */
  final def generator: IdGenerator.Untyped[I] = IdGenerator.Untyped(this)

  /** A new identifier. */
  final def newId: IO[I] = generator.generate
}
