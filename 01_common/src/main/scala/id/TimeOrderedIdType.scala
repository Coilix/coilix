package dev.coilix.common
package id

import cats.effect.IO

/**
 * The companion of an identifier made from the time of creation and random bits, so identifiers sort in the order they were
 * made and tell when:
 *
 * ```scala
 * case class OrderId(value: String) extends AnyVal with Identifier
 *
 * object OrderId extends TimeOrderedIdType[OrderId](TypeCode(12))
 *
 * val id: IO[OrderId]    = OrderId.newId
 * val owned: IO[OrderId] = OrderId.newIdRoutedBy(ownerId)
 * ```
 *
 * @param typeCode
 *   the number of the type in its identifiers, never reused
 * @tparam I
 *   the identifier
 */
abstract class TimeOrderedIdType[I <: Identifier](typeCode: TypeCode) extends IdType[I](typeCode, IdKind.TimeOrdered) {

  /** The generator of identifiers in `bucket`, such as the bucket of a parent, or in a random one. */
  final def timeOrdered(bucket: Option[Bucket] = None): IdGenerator.TimeOrdered[I] =
    IdGenerator.TimeOrdered(this, bucket)

  /** A new identifier in a random bucket. */
  final def newId: IO[I] = timeOrdered().generate

  /** A new identifier in `bucket`. */
  final def newIdIn(bucket: Bucket): IO[I] = timeOrdered(Some(bucket)).generate

  /**
   * A new identifier in the bucket of `id`, such as the identifier of the owner, so that the objects of both land in the same
   * group.
   */
  final def newIdRoutedBy(id: Identifier): IO[I] = newIdIn(Bucket.of(id))
}
