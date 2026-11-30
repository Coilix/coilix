package dev.coilix.common
package proto

import java.io.ByteArrayOutputStream
import scala.annotation.tailrec

/**
 * The binary format of protobuf: field numbers with wire types, integers of variable length, fixed integers and bytes with
 * their length. A message is the list of its fields; fields that a reader does not know are skipped, which lets replicas and
 * services with different versions of a message talk to each other.
 */
object ProtoWire {

  /** The largest field number protobuf allows. */
  val MaxFieldNumber: Int = (1 << 29) - 1

  /** The field numbers protobuf keeps for itself. */
  val ReservedNumbers: Range = 19000 to 19999

  /** The bytes of a message with these fields, in their order. */
  def message(fields: List[(Int, ProtoValue)]): IArray[Byte] = {
    val out = ByteArrayOutputStream()
    fields.foreach((number, value) => field(out, number, value))
    IArray.unsafeFromArray(out.toByteArray)
  }

  /** The bytes of these values written one after another without field numbers, as a packed repeated field holds them. */
  def packed(values: List[ProtoValue]): IArray[Byte] = {
    val out = ByteArrayOutputStream()
    values.foreach(payload(out, _))
    IArray.unsafeFromArray(out.toByteArray)
  }

  /** The fields of a message by their number, each with its values in the order they came, or why the bytes are not one. */
  def fields(bytes: IArray[Byte]): Either[String, Map[Int, Vector[ProtoValue]]] =
    readFields(bytes, 0, Map.empty)

  /** A mutable copy of `bytes`, for Java APIs. */
  def copyOf(bytes: IArray[Byte]): Array[Byte] = IArray.genericWrapArray(bytes).toArray

  /** The values of a packed repeated field of the wire type, or why the bytes do not hold them. */
  def unpacked(bytes: IArray[Byte], wireType: Int): Either[String, Vector[ProtoValue]] =
    readPacked(bytes, wireType, 0, Vector.empty)

  private def field(out: ByteArrayOutputStream, number: Int, value: ProtoValue): Unit = {
    writeVarint(out, (number.toLong << 3) | value.wireType.toLong)
    payload(out, value)
  }

  private def payload(out: ByteArrayOutputStream, value: ProtoValue): Unit =
    value match {
      case ProtoValue.Varint(bits)  => writeVarint(out, bits)
      case ProtoValue.Fixed64(bits) => writeFixed(out, bits, 8)
      case ProtoValue.Fixed32(bits) => writeFixed(out, bits.toLong, 4)
      case ProtoValue.Bytes(bytes)  =>
        writeVarint(out, bytes.length.toLong)
        out.write(copyOf(bytes))
    }

  @tailrec
  private def writeVarint(out: ByteArrayOutputStream, value: Long): Unit =
    if ((value & ~0x7fL) == 0L) out.write(value.toInt)
    else {
      out.write(((value & 0x7fL) | 0x80L).toInt)
      writeVarint(out, value >>> 7)
    }

  private def writeFixed(out: ByteArrayOutputStream, bits: Long, size: Int): Unit = (0 until size).foreach(index =>
    out.write(((bits >>> (8 * index)) & 0xffL).toInt)
  )

  @tailrec
  private def readFields(
    bytes:  IArray[Byte],
    offset: Int,
    read:   Map[Int, Vector[ProtoValue]]
  ): Either[String, Map[Int, Vector[ProtoValue]]] =
    if (offset >= bytes.length) Right(read)
    else {
      fieldAt(bytes, offset) match {
        case Left(error)                  => Left(error)
        case Right((number, value, next)) =>
          readFields(bytes, next, read.updated(number, read.getOrElse(number, Vector.empty) :+ value))
      }
    }

  private def fieldAt(bytes: IArray[Byte], offset: Int): Either[String, (Int, ProtoValue, Int)] =
    varintAt(bytes, offset).flatMap { (tag, afterTag) =>
      val number = (tag >>> 3).toInt
      if (number < 1) Left(s"Field number $number at byte $offset")
      else payloadAt(bytes, (tag & 7L).toInt, afterTag).map((value, next) => (number, value, next))
    }

  @tailrec
  private def readPacked(
    bytes:    IArray[Byte],
    wireType: Int,
    offset:   Int,
    read:     Vector[ProtoValue]
  ): Either[String, Vector[ProtoValue]] =
    if (offset >= bytes.length) Right(read)
    else {
      payloadAt(bytes, wireType, offset) match {
        case Left(error)          => Left(error)
        case Right((value, next)) => readPacked(bytes, wireType, next, read :+ value)
      }
    }

  private def payloadAt(bytes: IArray[Byte], wireType: Int, offset: Int): Either[String, (ProtoValue, Int)] =
    wireType match {
      case 0     => varintAt(bytes, offset).map((value, next) => (ProtoValue.Varint(value), next))
      case 1     => fixedAt(bytes, offset, 8).map((bits, next) => (ProtoValue.Fixed64(bits), next))
      case 2     => bytesAt(bytes, offset)
      case 5     => fixedAt(bytes, offset, 4).map((bits, next) => (ProtoValue.Fixed32(bits.toInt), next))
      case other => Left(s"Unsupported wire type $other at byte $offset")
    }

  private def bytesAt(bytes: IArray[Byte], offset: Int): Either[String, (ProtoValue, Int)] =
    varintAt(bytes, offset).flatMap { (length, start) =>
      if (length < 0 || start + length > bytes.length) Left(s"Bytes of length $length at byte $offset go past the end")
      else Right((ProtoValue.Bytes(bytes.slice(start, start + length.toInt)), start + length.toInt))
    }

  private def varintAt(bytes: IArray[Byte], offset: Int): Either[String, (Long, Int)] =
    varintFrom(bytes, offset, offset, 0L, 0)

  @tailrec
  private def varintFrom(bytes: IArray[Byte], start: Int, offset: Int, value: Long, shift: Int): Either[String, (Long, Int)] =
    if (offset >= bytes.length) Left(s"The integer at byte $start goes past the end")
    else if (shift > 63) Left(s"The integer at byte $start is longer than ten bytes")
    else {
      val byte    = bytes(offset).toLong
      val current = value | ((byte & 0x7fL) << shift)
      if ((byte & 0x80L) == 0L) Right((current, offset + 1)) else varintFrom(bytes, start, offset + 1, current, shift + 7)
    }

  private def fixedAt(bytes: IArray[Byte], offset: Int, size: Int): Either[String, (Long, Int)] =
    if (offset + size > bytes.length) Left(s"The fixed value at byte $offset goes past the end")
    else Right((
      (0 until size).foldLeft(0L)((bits, index) => bits | ((bytes(offset + index).toLong & 0xffL) << (8 * index))),
      offset + size
    ))
}
