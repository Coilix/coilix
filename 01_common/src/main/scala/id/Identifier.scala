package dev.coilix.common
package id

import java.time.Instant

/**
 * An identifier: a value class over its text, declared by the application together with its companion, an
 * [[dev.coilix.common.id.TimeOrderedIdType]] or a [[dev.coilix.common.id.DeterministicIdType]] for identifiers of a type, or an
 * [[dev.coilix.common.id.UntypedIdType]] for the others:
 *
 * ```scala
 * case class OrderId(value: String) extends AnyVal with Identifier
 *
 * object OrderId extends TimeOrderedIdType[OrderId](TypeCode(12))
 * ```
 */
trait Identifier extends Any {

  /** The text of the identifier. */
  def value: String

  /** What the identifier says about itself, or `None` when its text was not made by Coilix or has no type. */
  final def parts: Option[IdParts] = IdCodec.decode(value)

  /** The bucket of the identifier. */
  final def bucket: Option[Bucket] = parts.map(_.bucket)

  /** The time a time-ordered identifier was made. */
  final def createdAt: Option[Instant] = parts.flatMap(_.createdAt)
}
