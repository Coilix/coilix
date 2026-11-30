package dev.coilix.common
package proto

/** The codec of `Unit`: an empty message. */
private[proto] case object UnitCodec extends ProtoCodec[Unit] {

  override def protoType: String = "google.protobuf.Empty"

  override def definitions: List[ProtoDefinition] = Nil

  override def wireType: Int = 2

  override def encodeValue(value: Unit): ProtoValue = ProtoValue.Bytes(IArray.empty[Byte])

  override def decodeValue(value: ProtoValue): Either[String, Unit] =
    value match {
      case ProtoValue.Bytes(_) => Right(())
      case other               => Left(s"expected a message, got wire type ${other.wireType}")
    }

  override def absent: Option[Unit] = Some(())

  override def isMessage: Boolean = true
}
