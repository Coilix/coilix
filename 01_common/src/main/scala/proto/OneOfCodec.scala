package dev.coilix.common
package proto

import scala.deriving.Mirror

/** The derived codec of an enum or a sealed trait whose cases have fields: a message with a `oneof` of its cases. */
private[proto] case class OneOfCodec[A](name: String, cases: List[ProtoField], mirror: Mirror.SumOf[A]) extends ProtoCodec[A] {

  override def protoType: String = name

  override def definitions: List[ProtoDefinition] =
    ProtoDefinition.Message(name, cases.map(field => (field.number, field.name, field.codec.protoType)), oneOf = true) ::
      cases.flatMap(_.codec.definitions)

  override def wireType: Int = 2

  override def encodeValue(value: A): ProtoValue = {
    val chosen = cases(mirror.ordinal(value))
    ProtoValue.Bytes(ProtoWire.message(List(chosen.number -> chosen.codec.encodeValue(value))))
  }

  override def decodeValue(value: ProtoValue): Either[String, A] =
    value match {
      case ProtoValue.Bytes(bytes) => ProtoWire.fields(bytes).flatMap(chosen)
      case other                   => Left(s"expected message $name, got wire type ${other.wireType}")
    }

  override def absent: Option[A] = None

  override def isMessage: Boolean = true

  private def chosen(read: Map[Int, Vector[ProtoValue]]): Either[String, A] =
    cases.filter(field => read.contains(field.number)) match {
      case List(field) => field.codec.fromField(read(field.number)).map(valueOf)
      case Nil         => Left(s"$name has none of its cases ${cases.map(_.number).mkString(", ")}")
      case several     => Left(s"$name has several cases ${several.map(_.number).mkString(", ")}")
    }

  /** `value` as `A`. The cast is safe, because the codec of a case reads only values of that case of `A`. */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def valueOf(value: Any): A = value.asInstanceOf[A]
}
