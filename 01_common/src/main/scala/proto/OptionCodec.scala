package dev.coilix.common
package proto

import cats.syntax.all.*

/** An `optional` field: missing for `None`, present for `Some`, also when the value is a default. */
private[proto] case class OptionCodec[A](element: ProtoCodec[A]) extends ProtoCodec[Option[A]] {

  override def protoType: String = element.protoType

  override def definitions: List[ProtoDefinition] = element.definitions

  override def wireType: Int = element.wireType

  override def encodeValue(value: Option[A]): ProtoValue = value.fold(ProtoValue.Bytes(IArray.empty[Byte]))(element.encodeValue)

  override def decodeValue(value: ProtoValue): Either[String, Option[A]] = element.decodeValue(value).map(Some(_))

  override def absent: Option[Option[A]] = Some(None)

  override def label: String = "optional "

  override def fields(number: Int, value: Option[A]): List[(Int, ProtoValue)] =
    value.toList.map(present => number -> element.encodeValue(present))

  override def fromField(values: Vector[ProtoValue]): Either[String, Option[A]] = values.lastOption.traverse(element.decodeValue)
}
