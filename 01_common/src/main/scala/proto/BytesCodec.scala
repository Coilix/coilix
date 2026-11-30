package dev.coilix.common
package proto

/** The codec of `bytes`. */
private[proto] case object BytesCodec extends ProtoCodec[IArray[Byte]] {

  override def protoType: String = "bytes"

  override def definitions: List[ProtoDefinition] = Nil

  override def wireType: Int = 2

  override def encodeValue(value: IArray[Byte]): ProtoValue = ProtoValue.Bytes(value)

  override def decodeValue(value: ProtoValue): Either[String, IArray[Byte]] =
    value match {
      case ProtoValue.Bytes(bytes) => Right(bytes)
      case other                   => Left(s"expected bytes, got wire type ${other.wireType}")
    }

  override def absent: Option[IArray[Byte]] = Some(IArray.empty[Byte])

  override def isAbsent(value: IArray[Byte]): Boolean = value.isEmpty
}
