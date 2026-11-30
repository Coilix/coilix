package dev.coilix.common
package proto

import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.UUID
import scala.compiletime.constValue
import scala.compiletime.constValueTuple
import scala.compiletime.erasedValue
import scala.compiletime.summonFrom
import scala.concurrent.duration.FiniteDuration
import scala.concurrent.duration.NANOSECONDS
import scala.deriving.Mirror
import scala.util.Try

/**
 * Writes values in the binary format of protobuf and reads them back.
 *
 * Codecs are given for `Int` (`int32`), `Long` (`int64`), `Boolean`, `Double`, `Float`, `String`, `IArray[Byte]` (`bytes`),
 * `Unit` (an empty message), `UUID` and `BigDecimal` (as text), `Instant` (`google.protobuf.Timestamp`), `FiniteDuration`
 * (`google.protobuf.Duration`), `Option` (an `optional` field), `List` (a `repeated` field, packed for numbers) and `Map`
 * (`map`). Case classes become messages and enums become protobuf enums, or messages with a `oneof` when their cases have
 * fields. Each field and each case gives its number with [[dev.coilix.common.proto.ProtoNumber]]:
 *
 * ```scala
 * final case class InvalidateCache(@ProtoNumber(1) user: UUID, @ProtoNumber(2) reason: String) derives ProtoCodec
 *
 * enum Priority derives ProtoCodec {
 *   @ProtoNumber(0) case Normal
 *   @ProtoNumber(1) case Urgent
 * }
 * ```
 *
 * As in protobuf, a reader skips fields it does not know and gives a field that is missing its default: `0`, `""`, `false`,
 * `None` or an empty list. A missing message or enum without a value numbered 0 is an error. So a new field can be added with
 * a new number, and replicas or services with the old and the new version still understand each other.
 *
 * [[dev.coilix.common.proto.ProtoCodec.definitions]] describes the messages and enums for a `.proto` file, rendered by
 * [[dev.coilix.common.proto.ProtoFile]].
 *
 * @tparam A
 *   the type of the values
 */
trait ProtoCodec[A] {

  /** The type of a field of this type in a `.proto` file, such as `int64`, `string` or the name of a message. */
  def protoType: String

  /** The messages and enums that this type needs in a `.proto` file, this one included when it is one. */
  def definitions: List[ProtoDefinition]

  /** The wire type of the value of one field. */
  def wireType: Int

  /** The value of one field. */
  def encodeValue(value: A): ProtoValue

  /** The value of one field, or why the field does not hold one. */
  def decodeValue(value: ProtoValue): Either[String, A]

  /** The value of a missing field, or `None` when the field must be present. */
  def absent: Option[A]

  /** Whether the value is the value of a missing field, so it is left out. */
  def isAbsent(value: A): Boolean = absent.contains(value)

  /** Whether a list of these values is written as one packed field. */
  def packable: Boolean = false

  /** Whether the type is a message, which is written as it is, not as field 1 of a message. */
  def isMessage: Boolean = false

  /** The label of a field of this type in a `.proto` file, such as `repeated `, empty for a plain field. */
  def label: String = ""

  /** The fields that hold `value` under `number`: none for the value of a missing field, several for a list. */
  def fields(number: Int, value: A): List[(Int, ProtoValue)] =
    if (isAbsent(value)) Nil else List(number -> encodeValue(value))

  /** The value of a field from all its values in a message, the last one winning, as protobuf reads a plain field. */
  def fromField(values: Vector[ProtoValue]): Either[String, A] =
    values.lastOption.fold(absent.toRight("missing"))(decodeValue)

  /** The bytes of `value`: a message as it is, any other value as field 1 of a message. */
  final def encode(value: A): Array[Byte] =
    encodeValue(value) match {
      case ProtoValue.Bytes(bytes) if isMessage => ProtoWire.copyOf(bytes)
      case _                                    => ProtoWire.copyOf(ProtoWire.message(fields(1, value)))
    }

  /** The value of `bytes` written by [[dev.coilix.common.proto.ProtoCodec.encode]], or why they do not hold one. */
  final def decode(bytes: Array[Byte]): Either[String, A] =
    if (isMessage) decodeValue(ProtoValue.Bytes(IArray.unsafeFromArray(bytes.clone())))
    else ProtoWire.fields(IArray.unsafeFromArray(bytes.clone())).flatMap(read => fromField(read.getOrElse(1, Vector.empty)))

  /** A codec of `B` written as an `A`; a failure of `to` makes the value invalid. */
  final def imap[B](to: A => B)(from: B => A): ProtoCodec[B] = MappedCodec(this, to, from)
}

/** The given codecs and the derivation for case classes and enums. */
object ProtoCodec {

  /** The codec of `A` in scope. */
  def apply[A](using codec: ProtoCodec[A]): ProtoCodec[A] = codec

  /** `int32`, a varint; a negative number takes ten bytes, as in protobuf. */
  given ProtoCodec[Int] =
    ScalarCodec[Int]("int32", 0, 0, value => ProtoValue.Varint(value.toLong), { case ProtoValue.Varint(bits) => bits.toInt })

  /** `int64`, a varint. */
  given ProtoCodec[Long] = ScalarCodec[Long]("int64", 0, 0L, ProtoValue.Varint(_), { case ProtoValue.Varint(bits) => bits })

  /** `bool`, a varint of 0 or 1. */
  given ProtoCodec[Boolean] =
    ScalarCodec[Boolean](
      "bool",
      0,
      false,
      value => ProtoValue.Varint(if (value) 1L else 0L),
      { case ProtoValue.Varint(bits) => bits != 0L }
    )

  /** `double`, eight bytes. */
  given ProtoCodec[Double] =
    ScalarCodec[Double](
      "double",
      1,
      0.0,
      value => ProtoValue.Fixed64(java.lang.Double.doubleToRawLongBits(value)),
      { case ProtoValue.Fixed64(bits) => java.lang.Double.longBitsToDouble(bits) }
    )

  /** `float`, four bytes. */
  given ProtoCodec[Float] =
    ScalarCodec[Float](
      "float",
      5,
      0.0f,
      value => ProtoValue.Fixed32(java.lang.Float.floatToRawIntBits(value)),
      { case ProtoValue.Fixed32(bits) => java.lang.Float.intBitsToFloat(bits) }
    )

  /** `string`, the bytes of UTF-8. */
  given ProtoCodec[String] =
    ScalarCodec[String](
      "string",
      2,
      "",
      value => ProtoValue.Bytes(IArray.unsafeFromArray(value.getBytes(StandardCharsets.UTF_8))),
      { case ProtoValue.Bytes(bytes) => String(ProtoWire.copyOf(bytes), StandardCharsets.UTF_8) },
      packs = false
    )

  /** `bytes`. */
  given ProtoCodec[IArray[Byte]] = BytesCodec

  /** An empty message. */
  given ProtoCodec[Unit] = UnitCodec

  /** Text such as `0b0c1f7e-2a6f-4a64-9d3b-6c2f1c8e5a10`. */
  given ProtoCodec[UUID] = ProtoCodec[String].imap(UUID.fromString)(_.toString)

  /** Text such as `12.50`, so no digit is lost. */
  given ProtoCodec[BigDecimal] = ProtoCodec[String].imap(BigDecimal(_))(_.toString)

  /** `google.protobuf.Timestamp`: the seconds and the nanoseconds since the epoch. */
  given ProtoCodec[Instant] =
    TimeCodec[Instant]("google.protobuf.Timestamp", Instant.ofEpochSecond, value => (value.getEpochSecond, value.getNano))

  /** `google.protobuf.Duration`: the seconds and the nanoseconds. */
  given ProtoCodec[FiniteDuration] =
    TimeCodec[FiniteDuration](
      "google.protobuf.Duration",
      (seconds, nanos) => FiniteDuration(seconds * 1000000000L + nanos, NANOSECONDS),
      value            => (value.toNanos / 1000000000L, (value.toNanos % 1000000000L).toInt)
    )

  /** An `optional` field, which is missing for `None`. */
  given [A](using codec: ProtoCodec[A]): ProtoCodec[Option[A]] = OptionCodec(codec)

  /** A `repeated` field, packed when the elements are numbers. */
  given [A](using codec: ProtoCodec[A]): ProtoCodec[List[A]] = ListCodec(codec)

  /** A `map` field, written as its entries with the key in field 1 and the value in field 2. */
  given [K, V](using keys: ProtoCodec[K], values: ProtoCodec[V]): ProtoCodec[Map[K, V]] = MapCodec(keys, values)

  /**
   * The codec of a case class, a message with a field for each parameter, or of an enum: a protobuf enum when no case has
   * fields, otherwise a message with a `oneof` of its cases. The numbers come from [[dev.coilix.common.proto.ProtoNumber]].
   */
  inline def derived[A](using mirror: Mirror.Of[A]): ProtoCodec[A] =
    inline mirror match {
      case product: Mirror.ProductOf[A] =>
        MessageCodec[A](
          constValue[product.MirroredLabel],
          fieldsOf(ProtoMacros.numbers[A], labelsOf[product.MirroredElemLabels], codecsOf[product.MirroredElemTypes]),
          product
        )
      case sum:     Mirror.SumOf[A]     =>
        sumOf[A](
          constValue[sum.MirroredLabel],
          fieldsOf(ProtoMacros.numbers[A], labelsOf[sum.MirroredElemLabels], codecsOf[sum.MirroredElemTypes]),
          singletonsOf[sum.MirroredElemTypes],
          sum
        )
    }

  /** A codec of `A` from functions over `A`, for types that the given codecs and the derivation do not cover. */
  def scalar[A](
    protoType: String,
    wireType:  Int,
    default:   A,
    encode:    A => ProtoValue,
    decode:    PartialFunction[ProtoValue, A]
  ): ProtoCodec[A] =
    ScalarCodec(protoType, wireType, default, encode, decode)

  private def sumOf[A](
    name:       String,
    cases:      List[ProtoField],
    singletons: List[Option[Any]],
    mirror:     Mirror.SumOf[A]
  ): ProtoCodec[A] =
    if (singletons.forall(_.isDefined))
      EnumCodec[A](name, cases.zip(singletons.flatten).map((field, value) => (field.number, field.name, value)), mirror)
    else OneOfCodec[A](name, cases, mirror)

  private def fieldsOf(numbers: List[Int], labels: List[String], codecs: List[ProtoCodec[Any]]): List[ProtoField] =
    numbers.zip(labels).zip(codecs).map { case ((number, label), codec) => ProtoField(number, label, codec) }

  private inline def labelsOf[T <: Tuple]: List[String] = constValueTuple[T].toList.map(_.toString)

  private inline def codecsOf[T <: Tuple]: List[ProtoCodec[Any]] =
    inline erasedValue[T] match {
      case _: EmptyTuple     => Nil
      case _: (head *: tail) => untyped(codecOf[head]) :: codecsOf[tail]
    }

  private inline def singletonsOf[T <: Tuple]: List[Option[Any]] =
    inline erasedValue[T] match {
      case _: EmptyTuple     => Nil
      case _: (head *: tail) => singletonOf[head] :: singletonsOf[tail]
    }

  private inline def singletonOf[A]: Option[Any] =
    summonFrom {
      case value: ValueOf[A] => Some(value.value)
      case _ => None
    }

  private inline def codecOf[A]: ProtoCodec[A] =
    summonFrom {
      case codec:  ProtoCodec[A] => codec
      case mirror: Mirror.Of[A]  => derived[A](using mirror)
    }

  /**
   * `codec` as a codec of any value. The cast is unchecked, but a derived codec gives each field and case only values of the
   * type the codec was summoned for.
   */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def untyped[A](codec: ProtoCodec[A]): ProtoCodec[Any] = codec.asInstanceOf[ProtoCodec[Any]]

  /** `value`, or the class and the message of the error it throws. */
  private[proto] def checked[A](value: => A): Either[String, A] =
    Try(value).toEither.left.map(error => s"${error.getClass.getSimpleName}: ${error.getMessage}")
}
