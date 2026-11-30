package dev.coilix.common
package proto

/** A codec of a well-known type of protobuf with seconds in field 1 and nanoseconds in field 2. */
private[proto] case class TimeCodec[A](protoType: String, create: (Long, Long) => A, parts: A => (Long, Int))
    extends ProtoCodec[A] {

  override def definitions: List[ProtoDefinition] = Nil

  override def wireType: Int = 2

  override def encodeValue(value: A): ProtoValue = {
    val (seconds, nanos) = parts(value)
    ProtoValue.Bytes(ProtoWire.message(ProtoCodec[Long].fields(1, seconds) ++ ProtoCodec[Int].fields(2, nanos)))
  }

  override def decodeValue(value: ProtoValue): Either[String, A] =
    value match {
      case ProtoValue.Bytes(bytes) => ProtoWire.fields(bytes).flatMap(timeOf)
      case other                   => Left(s"expected $protoType, got wire type ${other.wireType}")
    }

  override def absent: Option[A] = None

  override def isMessage: Boolean = true

  private def timeOf(read: Map[Int, Vector[ProtoValue]]): Either[String, A] =
    for {
      seconds <- ProtoCodec[Long].fromField(read.getOrElse(1, Vector.empty))
      nanos   <- ProtoCodec[Int].fromField(read.getOrElse(2, Vector.empty))
      time    <- ProtoCodec.checked(create(seconds, nanos.toLong))
    } yield time
}
