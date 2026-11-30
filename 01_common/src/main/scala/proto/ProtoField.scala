package dev.coilix.common
package proto

/**
 * A field of a derived message, or a case of a derived enum: its number, its name and the codec of its value.
 *
 * @param number
 *   the number from [[dev.coilix.common.proto.ProtoNumber]]
 * @param name
 *   the name of the parameter or the case
 * @param codec
 *   the codec of its value
 */
final case class ProtoField(number: Int, name: String, codec: ProtoCodec[Any])
