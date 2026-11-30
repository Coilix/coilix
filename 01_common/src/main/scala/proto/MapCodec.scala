package dev.coilix.common
package proto

import cats.syntax.all.*

/** A `map` field: one entry message per key, with the key in field 1 and the value in field 2. */
private[proto] case class MapCodec[K, V](keys: ProtoCodec[K], values: ProtoCodec[V]) extends ProtoCodec[Map[K, V]] {

  override def protoType: String = s"map<${keys.protoType}, ${values.protoType}>"

  override def definitions: List[ProtoDefinition] = keys.definitions ++ values.definitions

  override def wireType: Int = 2

  override def encodeValue(value: Map[K, V]): ProtoValue = ProtoValue.Bytes(ProtoWire.packed(value.toList.map(entry)))

  override def decodeValue(value: ProtoValue): Either[String, Map[K, V]] = fromField(Vector(value))

  override def absent: Option[Map[K, V]] = Some(Map.empty)

  override def fields(number: Int, value: Map[K, V]): List[(Int, ProtoValue)] = value.toList.map(pair => number -> entry(pair))

  override def fromField(entries: Vector[ProtoValue]): Either[String, Map[K, V]] = entries.traverse(pairOf).map(_.toMap)

  private def entry(pair: (K, V)): ProtoValue =
    ProtoValue.Bytes(ProtoWire.message(keys.fields(1, pair._1) ++ values.fields(2, pair._2)))

  private def pairOf(value: ProtoValue): Either[String, (K, V)] =
    value match {
      case ProtoValue.Bytes(bytes) => ProtoWire.fields(bytes).flatMap(read =>
          (keys.fromField(read.getOrElse(1, Vector.empty)), values.fromField(read.getOrElse(2, Vector.empty))).tupled
        )
      case other                   => Left(s"expected a map entry, got wire type ${other.wireType}")
    }
}
