package dev.coilix.common
package id

/**
 * The bucket of an identifier: a number from 0 to 4095 written at its end. Identifiers of objects that belong together can
 * share a bucket, such as an order and its lines, so that code which divides objects into groups by their buckets keeps them
 * in the same group.
 *
 * @param value
 *   from 0 to `Bucket.Count - 1`
 * @throws java.lang.IllegalArgumentException
 *   when the value is out of range
 */
case class Bucket(value: Int) {
  require(value >= 0 && value < Bucket.Count, s"A bucket must be from 0 to ${Bucket.Count - 1}, got $value")

  /**
   * The group of the bucket among `groups` groups, from 0 to `groups - 1`: the bucket modulo `groups`, so equal buckets are
   * always in the same group.
   */
  def among(groups: Int): Int = {
    require(groups > 0, s"The number of groups must be positive, got $groups")
    value % groups
  }
}

/** Buckets computed from bytes. */
object Bucket {

  /** The number of buckets. */
  val Count: Int = IdAlphabet.size * IdAlphabet.size

  /** The bucket of the first two bytes, such as two bytes of a hash or of a random number. */
  def of(high: Byte, low: Byte): Bucket =
    Bucket((((high & 0xff) << 8) | (low & 0xff)) % Count)

  /**
   * The bucket of the identifier `id`, so another identifier can share it; an identifier without a bucket, such as one not
   * made by Coilix, gives the bucket of its text.
   */
  def of(id: Identifier): Bucket = id.bucket.getOrElse(ofKey(id.value))

  /** The bucket of a key, the same for equal keys in every process. */
  def ofKey[K](key: K)(using canonical: CanonicalKey[K]): Bucket = {
    val hash = Hashing.sha256(canonical.bytes(key))
    of(hash(0), hash(1))
  }
}
