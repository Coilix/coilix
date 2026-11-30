package dev.coilix.common
package proto

import scala.deriving.Mirror

/** The derived codec of an enum whose cases have no fields: a protobuf enum with the number of each case. */
private[proto] case class EnumCodec[A](name: String, cases: List[(Int, String, Any)], mirror: Mirror.SumOf[A])
    extends ProtoCodec[A] {

  override def protoType: String = name

  override def definitions: List[ProtoDefinition] =
    List(ProtoDefinition.Enumeration(name, cases.map((number, label, _) => (number, label))))

  override def wireType: Int = 0

  override def encodeValue(value: A): ProtoValue = ProtoValue.Varint(cases(mirror.ordinal(value))._1.toLong)

  override def decodeValue(value: ProtoValue): Either[String, A] =
    value match {
      case ProtoValue.Varint(bits) =>
        cases.find(_._1.toLong == bits).map(found => valueOf(found._3)).toRight(s"$name has no value $bits")
      case other                   => Left(s"expected enum $name, got wire type ${other.wireType}")
    }

  override def absent: Option[A] = cases.find(_._1 == 0).map(found => valueOf(found._3))

  override def packable: Boolean = true

  /** `value` as `A`. The cast is safe, because each case holds the singleton value of that case of `A`. */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def valueOf(value: Any): A = value.asInstanceOf[A]
}
