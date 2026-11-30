package dev.coilix.common
package proto

/** A codec of a value written as one wire value, with a default that is left out, as protobuf writes numbers and text. */
private[proto] case class ScalarCodec[A](
  protoType: String,
  wireType:  Int,
  default:   A,
  encode: A => ProtoValue,
  decode:    PartialFunction[ProtoValue, A],
  packs:     Boolean = true
) extends ProtoCodec[A] {

  override def definitions: List[ProtoDefinition] = Nil

  override def encodeValue(value: A): ProtoValue = encode(value)

  override def decodeValue(value: ProtoValue): Either[String, A] =
    decode.lift(value).toRight(s"expected $protoType, got wire type ${value.wireType}")

  override def absent: Option[A] = Some(default)

  override def packable: Boolean = packs
}
