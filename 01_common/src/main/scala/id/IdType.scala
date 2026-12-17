package dev.coilix.common
package id

import cats.effect.IO

/**
 * The companion of an identifier of a type, whose text carries the type code, the kind and the bucket of
 * [[dev.coilix.common.id.IdCodec]]. The case class of the identifier gives the constructor `apply`:
 *
 * ```scala
 * case class OrderId(value: String) extends AnyVal with Identifier
 *
 * object OrderId extends IdType[OrderId](TypeCode(12))
 *
 * val id: IO[OrderId] = OrderId.newId
 * val same: OrderId   = OrderId.ofKey(OrderKey(shop, 7))
 * ```
 *
 * @param typeCode
 *   the number of the type in its identifiers, never reused
 * @tparam I
 *   the identifier
 */
abstract class IdType[I <: Identifier](val typeCode: TypeCode) {

  /** The identifier with the text `value`. */
  def apply(value: String): I

  /** The generator of time-ordered identifiers in `bucket`, such as the bucket of a parent, or in a random one. */
  final def timeOrdered(bucket: Option[Bucket] = None): IdGenerator.TimeOrdered[I] =
    IdGenerator.TimeOrdered(this, bucket)

  /** The generator of the identifier of `key`, in `bucket` or in the bucket of the key, the same in every process. */
  final def deterministic[K: CanonicalKey](key: K, bucket: Option[Bucket] = None): IdGenerator.Deterministic[I, K] =
    IdGenerator.Deterministic(this, key, bucket)

  /** A new time-ordered identifier in a random bucket. */
  final def newId: IO[I] = timeOrdered().generate

  /** A new time-ordered identifier in `bucket`. */
  final def newIdIn(bucket: Bucket): IO[I] = timeOrdered(Some(bucket)).generate

  /** The deterministic identifier of `key`, in `bucket` or in the bucket of the key. */
  final def ofKey[K: CanonicalKey](key: K, bucket: Option[Bucket] = None): I =
    deterministic(key, bucket).id

  /** The identifier with the text `value`, when it is an identifier of this type. */
  final def parse(value: String): Option[I] =
    IdCodec.decode(value).filter(_.typeCode == typeCode).map(_ => apply(value))
}
