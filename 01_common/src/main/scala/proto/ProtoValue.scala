package dev.coilix.common
package proto

/**
 * One value of a field as protobuf carries it, without the field number: the four wire types that a
 * [[dev.coilix.common.proto.ProtoCodec]] writes and reads.
 */
enum ProtoValue {

  /**
   * An integer of variable length (wire type 0): `int32`, `int64`, `bool` and enum values.
   *
   * @param value
   *   the bits of the integer
   */
  case Varint(value: Long)

  /**
   * Eight bytes (wire type 1), such as a `double`.
   *
   * @param value
   *   the bits of the value
   */
  case Fixed64(value: Long)

  /**
   * Bytes with their length (wire type 2): text, bytes, nested messages and packed repeated fields.
   *
   * @param value
   *   the bytes
   */
  case Bytes(value: IArray[Byte])

  /**
   * Four bytes (wire type 5), such as a `float`.
   *
   * @param value
   *   the bits of the value
   */
  case Fixed32(value: Int)

  /** The wire type of protobuf that carries this value. */
  def wireType: Int =
    this match {
      case Varint(_)  => 0
      case Fixed64(_) => 1
      case Bytes(_)   => 2
      case Fixed32(_) => 5
    }
}
