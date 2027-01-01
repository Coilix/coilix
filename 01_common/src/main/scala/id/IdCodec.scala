package dev.coilix.common
package id

import java.time.Instant

/**
 * Writes and reads identifiers of 28 characters of [[dev.coilix.common.id.IdAlphabet]]:
 *
 *   - 22 characters of the core: for a time-ordered identifier 8 characters of the milliseconds of the epoch and 14 random
 *     characters, for a deterministic one the beginning of the SHA-256 of the type code and the key;
 *   - 3 characters of the type code and the kind, masked by the end of the core, so identifiers of one type do not share a
 *     visible prefix;
 *   - 1 check character, so text that is not an identifier, or a mistyped one, is told apart;
 *   - 2 characters of the [[dev.coilix.common.id.Bucket]].
 *
 * Time-ordered identifiers sort as text in the order they were made, to the millisecond.
 */
object IdCodec {

  /** The length of an identifier. */
  val Length: Int = 28

  /** The length of the core, which is also the length of an untyped identifier. */
  val CoreLength: Int = 22

  private val TimeLength   = 8
  private val RandomLength = CoreLength - TimeLength
  private val MaskLength   = 3
  private val BucketLength = 2

  /** The identifier made at `millis` of the epoch from `random` bytes, of which the first 11 are used. */
  def timeOrdered(typeCode: TypeCode, bucket: Bucket, millis: Long, random: Array[Byte]): String =
    assemble(core(millis, random), IdKind.TimeOrdered, typeCode, bucket)

  /** The identifier of a key, given as its canonical bytes. */
  def deterministic(typeCode: TypeCode, bucket: Bucket, key: Array[Byte]): String =
    assemble(hashCore(typeCode, key), IdKind.Deterministic, typeCode, bucket)

  /** An untyped identifier: the core of a time-ordered identifier, without type or bucket. */
  def core(millis: Long, random: Array[Byte]): String =
    s"${IdAlphabet.encode(BigInt(millis), TimeLength)}${IdAlphabet.encode(BigInt(1, random.take(11)), RandomLength)}"

  /** What `text` says about itself, or `None` when it is not an identifier. */
  def decode(text: String): Option[IdParts] =
    Some(text).filter(candidate => candidate.length == Length && IdAlphabet.accepts(candidate)).filter(checked).flatMap(parts)

  private def hashCore(typeCode: TypeCode, key: Array[Byte]): String = {
    val hash = Hashing.sha256(CanonicalKey.int.bytes(typeCode.value) ++ key)
    IdAlphabet.encode(BigInt(1, hash.take(17)), CoreLength)
  }

  private def assemble(core: String, kind: IdKind, typeCode: TypeCode, bucket: Bucket): String = {
    val masked = mask(s"${IdAlphabet.encode(BigInt(typeCode.value), 2)}${IdAlphabet.characterOf(kind.ordinal)}", core)
    val tail   = IdAlphabet.encode(BigInt(bucket.value), BucketLength)
    s"$core$masked${checkCharacter(s"$core$masked$tail")}$tail"
  }

  private def mask(text: String, core: String): String =
    text.zip(core.takeRight(MaskLength)).map { case (plain, key) => xor(plain, key) }.mkString

  private def xor(text: Char, key: Char): Char =
    IdAlphabet.characterOf(IdAlphabet.valueOf(text).getOrElse(0) ^ IdAlphabet.valueOf(key).getOrElse(0))

  private def checkCharacter(text: String): Char =
    IdAlphabet.characterOf((Hashing.crc32(text) % IdAlphabet.size).toInt)

  private def checked(text: String): Boolean = {
    val body = s"${text.take(CoreLength + MaskLength)}${text.takeRight(BucketLength)}"
    text.charAt(CoreLength + MaskLength) == checkCharacter(body)
  }

  private def parts(text: String): Option[IdParts] = {
    val core     = text.take(CoreLength)
    val unmasked = mask(text.slice(CoreLength, CoreLength + MaskLength), core)
    for {
      kind     <- IdAlphabet.valueOf(unmasked.charAt(2)).flatMap(ordinal => IdKind.values.lift(ordinal))
      code     <- IdAlphabet.decode(unmasked.take(2)).map(_.toInt).filter(code => code >= 1 && code <= TypeCode.Max)
      bucket   <- IdAlphabet.decode(text.takeRight(BucketLength)).map(_.toInt)
      createdAt = Option.when(kind == IdKind.TimeOrdered)(createdAtOf(core))
    } yield IdParts(kind, TypeCode(code), Bucket(bucket), createdAt)
  }

  private def createdAtOf(core: String): Instant =
    Instant.ofEpochMilli(IdAlphabet.decode(core.take(TimeLength)).fold(0L)(_.toLong))
}
