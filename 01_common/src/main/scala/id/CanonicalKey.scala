package dev.coilix.common
package id

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDate
import java.util.Arrays
import java.util.UUID
import scala.compiletime.constValue
import scala.compiletime.constValueTuple
import scala.compiletime.erasedValue
import scala.compiletime.summonFrom
import scala.deriving.Mirror

/**
 * The bytes of a key, the same for equal keys in every process and every version of the application, from which
 * deterministic identifiers and buckets are hashed.
 *
 * Instances exist for identifiers, strings, numbers, `Boolean`, `UUID`, `Instant`, `LocalDate`, `Option`, `List`, `Vector`, `Set`,
 * `Map` and are derived for case classes, value types and enums. A case class writes its name and fields in order, so two
 * types with the same fields give different bytes; an enum writes the name of its case. Sets and maps write their elements
 * sorted by their bytes, so the order of insertion does not matter. Decimals drop trailing zeros, so `1.0` and `1.00` are
 * the same key.
 *
 * ```scala
 * case class OrderLineKey(order: OrderId, position: Int) derives CanonicalKey
 * ```
 *
 * Renaming a case class or a field of a key changes every identifier made from it.
 */
trait CanonicalKey[A] {

  /** The bytes of `value`. */
  def bytes(value: A): Array[Byte]
}

/** The instances of the standard types and the derivation of products and enums. */
object CanonicalKey {

  /** The instance of `A`. */
  def apply[A](using key: CanonicalKey[A]): CanonicalKey[A] = key

  /** An instance from a function writing the bytes. */
  def instance[A](write: A => Array[Byte]): CanonicalKey[A] =
    (value: A) => write(value)

  /** An instance writing `B`, for a type that is identified by a value of `B`. */
  def by[A, B](part: A => B)(using key: CanonicalKey[B]): CanonicalKey[A] =
    instance(value => key.bytes(part(value)))

  /** Strings as their length and UTF-8 bytes. */
  given string: CanonicalKey[String] = instance(value => sized(value.getBytes(StandardCharsets.UTF_8)))

  /** Identifiers as their text, so a key can hold the identifier of its parent. */
  given identifier[I <: Identifier]: CanonicalKey[I] = instance(id => string.bytes(id.value))

  /** Integers as 4 bytes. */
  given int: CanonicalKey[Int] = instance(value => ByteBuffer.allocate(4).putInt(value).array())

  /** Long integers as 8 bytes. */
  given long: CanonicalKey[Long] = instance(value => ByteBuffer.allocate(8).putLong(value).array())

  /** Short integers as 2 bytes. */
  given short: CanonicalKey[Short] = instance(value => ByteBuffer.allocate(2).putShort(value).array())

  /** Bytes as themselves. */
  given byte: CanonicalKey[Byte] = instance(value => Array(value))

  /** `true` as 1 and `false` as 0. */
  given boolean: CanonicalKey[Boolean] = instance(value => Array(if (value) 1.toByte else 0.toByte))

  /** Doubles as the 8 bytes of their bits. */
  given double: CanonicalKey[Double] = instance(value => long.bytes(java.lang.Double.doubleToLongBits(value)))

  /** Big integers as their length and bytes. */
  given bigInt: CanonicalKey[BigInt] = instance(value => sized(value.toByteArray))

  /** Decimals without trailing zeros, as the unscaled value and the scale. */
  given bigDecimal: CanonicalKey[BigDecimal] = instance { value =>
    val stripped = value.bigDecimal.stripTrailingZeros
    bigInt.bytes(BigInt(stripped.unscaledValue)) ++ int.bytes(stripped.scale)
  }

  /** UUIDs as their 16 bytes. */
  given uuid: CanonicalKey[UUID] =
    instance(value => long.bytes(value.getMostSignificantBits) ++ long.bytes(value.getLeastSignificantBits))

  /** Instants as seconds and nanoseconds of the epoch. */
  given instant: CanonicalKey[Instant] = instance(value => long.bytes(value.getEpochSecond) ++ int.bytes(value.getNano))

  /** Dates as the day of the epoch. */
  given localDate: CanonicalKey[LocalDate] = instance(value => long.bytes(value.toEpochDay))

  /** `None` as 0 and a value as 1 followed by the value. */
  given option[A](using key: CanonicalKey[A]): CanonicalKey[Option[A]] =
    instance(_.fold(Array(0.toByte))(value => Array(1.toByte) ++ key.bytes(value)))

  /** Lists as their size and elements in order. */
  given list[A](using key: CanonicalKey[A]): CanonicalKey[List[A]] =
    instance(values => counted(values.map(key.bytes)))

  /** Vectors as their size and elements in order. */
  given vector[A](using key: CanonicalKey[A]): CanonicalKey[Vector[A]] =
    by[Vector[A], List[A]](_.toList)

  /** Sets as their size and elements sorted by their bytes. */
  given set[A](using key: CanonicalKey[A]): CanonicalKey[Set[A]] =
    instance(values => counted(sortedBytes(values.toList.map(key.bytes))))

  /** Maps as their size and entries sorted by the bytes of their keys. */
  given map[K, V](using keys: CanonicalKey[K], values: CanonicalKey[V]): CanonicalKey[Map[K, V]] =
    instance(entries => counted(sortedBytes(entries.toList.map(entry => keys.bytes(entry._1) ++ values.bytes(entry._2)))))

  /** The empty tuple, which writes nothing. */
  given emptyTuple: CanonicalKey[EmptyTuple] = instance(_ => Array.emptyByteArray)

  /** A tuple as its elements in order. */
  given tuple[H, T <: Tuple](using head: CanonicalKey[H], tail: CanonicalKey[T]): CanonicalKey[H *: T] =
    instance(value => head.bytes(value.head) ++ tail.bytes(value.tail))

  /** The instance of a case class, a value type or an enum. */
  inline def derived[A](using mirror: Mirror.Of[A]): CanonicalKey[A] =
    inline mirror match {
      case product: Mirror.ProductOf[A] => productKey[A](product)
      case sum:     Mirror.SumOf[A]     => sumKey[A](sum)
    }

  private inline def productKey[A](product: Mirror.ProductOf[A]): CanonicalKey[A] = {
    val label  = string.bytes(constValue[product.MirroredLabel])
    val fields = elementKeys[product.MirroredElemTypes]
    instance(value => fieldBytes(label, fields, fieldValues(value)))
  }

  private def fieldValues(value: Any): List[Any] =
    value match {
      case product: Product => product.productIterator.toList
      case _ => Nil
    }

  private def fieldBytes(label: Array[Byte], fields: List[CanonicalKey[Any]], values: List[Any]): Array[Byte] =
    fields.zip(values).foldLeft(label) { case (total, (key, value)) => total ++ key.bytes(value) }

  private inline def sumKey[A](sum: Mirror.SumOf[A]): CanonicalKey[A] = {
    val labels = constValueTuple[sum.MirroredElemLabels].toList.map(_.toString)
    val cases  = elementKeys[sum.MirroredElemTypes]
    instance(value => sumBytes(labels, cases, sum.ordinal(value), value))
  }

  private inline def elementKeys[Cases <: Tuple]: List[CanonicalKey[Any]] =
    inline erasedValue[Cases] match {
      case _: EmptyTuple     => Nil
      case _: (head *: tail) => caseKey(elementInstance[head]) :: elementKeys[tail]
    }

  private inline def elementInstance[C]: CanonicalKey[C] =
    summonFrom {
      case key:    CanonicalKey[C] => key
      case mirror: Mirror.Of[C]    => derived[C](using mirror)
    }

  private def sumBytes[A](labels: List[String], cases: List[CanonicalKey[Any]], ordinal: Int, value: A): Array[Byte] =
    string.bytes(labels(ordinal)) ++ cases(ordinal).bytes(value)

  /**
   * The instance of a field or a case, as an instance of any value. Safe because the instance of a field is only called with
   * the value of that field, and the instance of a case only with values whose ordinal is that case's.
   */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def caseKey(key: Any): CanonicalKey[Any] =
    key.asInstanceOf[CanonicalKey[Any]]

  private def sized(bytes: Array[Byte]): Array[Byte] =
    int.bytes(bytes.length) ++ bytes

  private def counted(parts: List[Array[Byte]]): Array[Byte] =
    parts.foldLeft(int.bytes(parts.size))(_ ++ _)

  private def sortedBytes(parts: List[Array[Byte]]): List[Array[Byte]] =
    parts.sortWith((left, right) => Arrays.compareUnsigned(left, right) < 0)
}
