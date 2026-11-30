package dev.coilix.common
package proto

/** A codec of `B` written as an `A`, from [[dev.coilix.common.proto.ProtoCodec.imap]]. */
private[proto] case class MappedCodec[A, B](underlying: ProtoCodec[A], to: A => B, from: B => A) extends ProtoCodec[B] {

  override def protoType: String = underlying.protoType

  override def definitions: List[ProtoDefinition] = underlying.definitions

  override def wireType: Int = underlying.wireType

  override def encodeValue(value: B): ProtoValue = underlying.encodeValue(from(value))

  override def decodeValue(value: ProtoValue): Either[String, B] =
    underlying.decodeValue(value).flatMap(decoded => ProtoCodec.checked(to(decoded)))

  override def absent: Option[B] = underlying.absent.flatMap(default => ProtoCodec.checked(to(default)).toOption)

  override def isAbsent(value: B): Boolean = underlying.absent.contains(from(value)) && absent.isDefined

  override def packable: Boolean = underlying.packable

  override def isMessage: Boolean = underlying.isMessage
}
