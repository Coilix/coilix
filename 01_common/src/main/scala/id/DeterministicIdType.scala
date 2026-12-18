package dev.coilix.common
package id

/**
 * The companion of an identifier made from the hash of a key, so the same key always gives the same identifier, in every
 * process. The keys of the type are case classes extending its [[dev.coilix.common.id.DeterministicIdType.Key]], usually
 * declared in the companion; a type may have several, such as one for roots and one for children, and each gives its own
 * identifiers, because the name of the case class is part of the hashed key:
 *
 * ```scala
 * case class CategoryId(value: String) extends AnyVal with Identifier
 *
 * object CategoryId extends DeterministicIdType[CategoryId](TypeCode(7)) {
 *
 *   case class Root(name: String) extends Key derives CanonicalKey
 *
 *   case class Child(name: String, parent: CategoryId) extends Key derives CanonicalKey {
 *     override def routedBy: Option[Bucket] = Some(Bucket.of(parent))
 *   }
 * }
 *
 * val lamps: CategoryId     = CategoryId.ofKey(CategoryId.Root("lamps"))
 * val deskLamps: CategoryId = CategoryId.ofKey(CategoryId.Child("desk-lamps", lamps))
 * ```
 *
 * A key of another type does not compile.
 *
 * @param typeCode
 *   the number of the type in its identifiers, never reused
 * @tparam I
 *   the identifier
 */
abstract class DeterministicIdType[I <: Identifier](typeCode: TypeCode) extends IdType[I](typeCode, IdKind.Deterministic) {

  /**
   * A key of the identifiers of this type. Its identifier lands in the bucket of the hash of the key, unless
   * [[dev.coilix.common.id.DeterministicIdType.Key.routedBy]] names another bucket.
   */
  trait Key {

    /**
     * The bucket of the identifier of the key, such as the bucket of another identifier (`Bucket.of(parent)`) or of any value
     * (`Bucket.ofKey(name)`), so that the objects of both land in the same group; `None`, the default, takes the bucket of the
     * hash of the key.
     */
    def routedBy: Option[Bucket] = None
  }

  /** The generator of the identifier of `key`. */
  final def deterministic[K <: Key](key: K)(using keys: CanonicalKey[K]): IdGenerator.Deterministic[I] =
    IdGenerator.Deterministic(ofKey(key))

  /** The identifier of `key`, in the bucket the key is routed by or in the bucket of its hash. */
  final def ofKey[K <: Key](key: K)(using keys: CanonicalKey[K]): I =
    apply(IdCodec.deterministic(typeCode, key.routedBy.getOrElse(Bucket.ofKey(key)), keys.bytes(key)))
}
