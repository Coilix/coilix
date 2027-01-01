package dev.coilix.common
package proto

import cats.syntax.all.*
import scala.deriving.Mirror

/** The derived codec of a case class: a message with a field for each parameter, under its number. */
private[proto] case class MessageCodec[A](name: String, fields: List[ProtoField], mirror: Mirror.ProductOf[A])
    extends ProtoCodec[A] {

  override def protoType: String = name

  override def definitions: List[ProtoDefinition] =
    ProtoDefinition.Message(
      name,
      fields.map(field => (field.number, field.name, s"${field.codec.label}${field.codec.protoType}")),
      oneOf = false
    ) ::
      fields.flatMap(_.codec.definitions)

  override def wireType: Int = 2

  override def encodeValue(value: A): ProtoValue =
    ProtoValue.Bytes(ProtoWire.message(fields.zip(valuesOf(value)).flatMap((field, item) =>
      field.codec.fields(field.number, item)
    )))

  override def decodeValue(value: ProtoValue): Either[String, A] =
    value match {
      case ProtoValue.Bytes(bytes) => ProtoWire.fields(bytes).flatMap(created)
      case other                   => Left(s"expected message $name, got wire type ${other.wireType}")
    }

  override def absent: Option[A] = None

  override def isMessage: Boolean = true

  private def created(read: Map[Int, Vector[ProtoValue]]): Either[String, A] =
    fields
      .traverse(field =>
        field.codec.fromField(read.getOrElse(field.number, Vector.empty)).left.map(error => s"$name.${field.name}: $error")
      )
      .map(values => mirror.fromProduct(Tuple.fromArray(values.toArray)))

  /** The values of the fields of `value`. The cast is safe, because a product mirror is derived only for case classes. */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def valuesOf(value: A): List[Any] = value.asInstanceOf[Product].productIterator.toList
}
