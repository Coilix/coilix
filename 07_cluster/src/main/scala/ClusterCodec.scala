package dev.coilix.cluster

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInput
import java.io.DataInputStream
import java.io.DataOutput
import java.io.DataOutputStream
import java.time.Instant
import java.util.UUID
import scala.compiletime.erasedValue
import scala.compiletime.summonFrom
import scala.concurrent.duration.FiniteDuration
import scala.concurrent.duration.NANOSECONDS
import scala.deriving.Mirror
import scala.util.Try

/**
 * Turns values sent between replicas into bytes and back.
 *
 * Codecs are given for `Unit`, `Boolean`, `Int`, `Long`, `Double`, `String`, `UUID`, `Instant`, `FiniteDuration`, `Option`,
 * `List` and `Map` of types with codecs. Case classes and enums derive theirs:
 *
 * ```scala
 * final case class InvalidateCache(user: UUID, reason: String) derives ClusterCodec
 * ```
 *
 * The bytes carry no names of types or fields, so all replicas must run the same version of the sent types.
 *
 * @tparam A
 *   the type of the values
 */
trait ClusterCodec[A] {

  /** Writes `value` to `out`. */
  def write(value: A, out: DataOutput): Unit

  /** Reads a value written by [[dev.coilix.cluster.ClusterCodec.write]]; throws when the bytes do not hold one. */
  def read(in: DataInput): A

  /** The bytes of `value`. */
  final def encode(value: A): Array[Byte] = {
    val bytes = ByteArrayOutputStream()
    write(value, DataOutputStream(bytes))
    bytes.toByteArray
  }

  /** The value of `bytes`, or the reason why they do not hold one. */
  final def decode(bytes: Array[Byte]): Either[String, A] =
    Try(read(DataInputStream(ByteArrayInputStream(bytes)))).toEither.left.map(error =>
      s"${error.getClass.getSimpleName}: ${error.getMessage}"
    )

  /** A codec of `B` that writes the `A` that `from` gives and reads with `to`. */
  final def imap[B](to: A => B)(from: B => A): ClusterCodec[B] =
    ClusterCodec.instance[B]((value, out) => write(from(value), out))(in => to(read(in)))
}

/** The given codecs and the derivation for case classes and enums. */
object ClusterCodec {

  /** The codec of `A` in scope. */
  def apply[A](using codec: ClusterCodec[A]): ClusterCodec[A] = codec

  /** A codec from its two functions. */
  def instance[A](writing: (A, DataOutput) => Unit)(reading: DataInput => A): ClusterCodec[A] =
    new ClusterCodec[A] {
      override def write(value: A, out: DataOutput): Unit = writing(value, out)

      override def read(in: DataInput): A = reading(in)
    }

  /** Writes nothing. */
  given ClusterCodec[Unit] = instance[Unit]((_, _) => ())(_ => ())

  /** One byte. */
  given ClusterCodec[Boolean] = instance[Boolean]((value, out) => out.writeBoolean(value))(_.readBoolean())

  /** Four bytes. */
  given ClusterCodec[Int] = instance[Int]((value, out) => out.writeInt(value))(_.readInt())

  /** Eight bytes. */
  given ClusterCodec[Long] = instance[Long]((value, out) => out.writeLong(value))(_.readLong())

  /** Eight bytes. */
  given ClusterCodec[Double] = instance[Double]((value, out) => out.writeDouble(value))(_.readDouble())

  /** The length and the UTF-8 bytes, so texts of any length fit. */
  given ClusterCodec[String] =
    instance[String] { (value, out) =>
      val bytes = value.getBytes(java.nio.charset.StandardCharsets.UTF_8)
      out.writeInt(bytes.length)
      out.write(bytes)
    } { in =>
      val bytes = Array.ofDim[Byte](in.readInt())
      in.readFully(bytes)
      String(bytes, java.nio.charset.StandardCharsets.UTF_8)
    }

  /** The two halves of the identifier. */
  given ClusterCodec[UUID] =
    instance[UUID] { (value, out) =>
      out.writeLong(value.getMostSignificantBits)
      out.writeLong(value.getLeastSignificantBits)
    }(in => UUID(in.readLong(), in.readLong()))

  /** The seconds and the nanoseconds of the epoch. */
  given ClusterCodec[Instant] =
    instance[Instant] { (value, out) =>
      out.writeLong(value.getEpochSecond)
      out.writeInt(value.getNano)
    }(in => Instant.ofEpochSecond(in.readLong(), in.readInt().toLong))

  /** The nanoseconds. */
  given ClusterCodec[FiniteDuration] = ClusterCodec[Long].imap(FiniteDuration(_, NANOSECONDS))(_.toNanos)

  /** A flag and the value when there is one. */
  given [A](using codec: ClusterCodec[A]): ClusterCodec[Option[A]] =
    instance[Option[A]] { (value, out) =>
      out.writeBoolean(value.isDefined)
      value.foreach(codec.write(_, out))
    }(in => Option.when(in.readBoolean())(codec.read(in)))

  /** The size and the elements in their order. */
  given [A](using codec: ClusterCodec[A]): ClusterCodec[List[A]] =
    instance[List[A]] { (values, out) =>
      out.writeInt(values.size)
      values.foreach(codec.write(_, out))
    }(in => List.fill(in.readInt())(codec.read(in)))

  /** The entries as a list of pairs. */
  given [K, V](using keys: ClusterCodec[K], values: ClusterCodec[V]): ClusterCodec[Map[K, V]] =
    instance[Map[K, V]] { (map, out) =>
      out.writeInt(map.size)
      map.foreach((key, value) => {
        keys.write(key, out)
        values.write(value, out)
      })
    }(in => List.fill(in.readInt())((keys.read(in), values.read(in))).toMap)

  /** The codec of a case class, from the codecs of its fields, or of an enum or a sealed trait, from its ordinal and case. */
  inline def derived[A](using mirror: Mirror.Of[A]): ClusterCodec[A] =
    inline mirror match {
      case product: Mirror.ProductOf[A] => ProductCodec[A](product, codecsOf[product.MirroredElemTypes])
      case sum:     Mirror.SumOf[A]     => SumCodec[A](sum, codecsOf[sum.MirroredElemTypes])
    }

  private inline def codecsOf[T <: Tuple]: List[ClusterCodec[Any]] =
    inline erasedValue[T] match {
      case _: EmptyTuple     => Nil
      case _: (head *: tail) => untyped(codecOf[head]) :: codecsOf[tail]
    }

  private inline def codecOf[A]: ClusterCodec[A] =
    summonFrom {
      case codec:  ClusterCodec[A] => codec
      case mirror: Mirror.Of[A]    => derived[A](using mirror)
    }

  /**
   * `codec` as a codec of any value. The cast is unchecked, but a derived codec gives each field and case only values of the
   * type the codec was summoned for.
   */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def untyped[A](codec: ClusterCodec[A]): ClusterCodec[Any] = codec.asInstanceOf[ClusterCodec[Any]]
}
