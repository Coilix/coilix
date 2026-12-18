package dev.coilix.common
package id

/**
 * The companion of an identifier of a type, whose text carries the type code, the kind and the bucket of
 * [[dev.coilix.common.id.IdCodec]]. The kind belongs to the type: a companion extends
 * [[dev.coilix.common.id.TimeOrderedIdType]] or [[dev.coilix.common.id.DeterministicIdType]], which give only the
 * generators of that kind. The case class of the identifier gives the constructor `apply`:
 *
 * ```scala
 * case class OrderId(value: String) extends AnyVal with Identifier
 *
 * object OrderId extends TimeOrderedIdType[OrderId](TypeCode(12))
 * ```
 *
 * @param typeCode
 *   the number of the type in its identifiers, never reused
 * @param kind
 *   how the identifiers of the type are made
 * @tparam I
 *   the identifier
 */
abstract class IdType[I <: Identifier](val typeCode: TypeCode, val kind: IdKind) {

  /** The identifier with the text `value`. */
  def apply(value: String): I

  /** The identifier with the text `value`, when it is an identifier of this type and of its kind. */
  final def parse(value: String): Option[I] =
    IdCodec.decode(value).filter(parts => parts.typeCode == typeCode && parts.kind == kind).map(_ => apply(value))
}
