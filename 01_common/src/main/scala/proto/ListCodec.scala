package dev.coilix.common
package proto

import cats.syntax.all.*

/** A `repeated` field: packed into one field when the elements are numbers, one field per element otherwise. */
private[proto] case class ListCodec[A](element: ProtoCodec[A]) extends ProtoCodec[List[A]] {

  override def protoType: String = element.protoType

  override def definitions: List[ProtoDefinition] = element.definitions

  override def wireType: Int = 2

  override def encodeValue(value: List[A]): ProtoValue = ProtoValue.Bytes(ProtoWire.packed(value.map(element.encodeValue)))

  override def decodeValue(value: ProtoValue): Either[String, List[A]] = fromField(Vector(value))

  override def absent: Option[List[A]] = Some(Nil)

  override def label: String = "repeated "

  override def fields(number: Int, value: List[A]): List[(Int, ProtoValue)] =
    if (value.isEmpty) Nil
    else if (element.packable) List(number -> encodeValue(value))
    else value.map(item => number -> element.encodeValue(item))

  override def fromField(values: Vector[ProtoValue]): Either[String, List[A]] =
    values.flatTraverse(elementsOf).flatMap(_.traverse(element.decodeValue)).map(_.toList)

  private def elementsOf(value: ProtoValue): Either[String, Vector[ProtoValue]] =
    value match {
      case ProtoValue.Bytes(bytes) if element.packable => ProtoWire.unpacked(bytes, element.wireType)
      case other                                       => Right(Vector(other))
    }
}
