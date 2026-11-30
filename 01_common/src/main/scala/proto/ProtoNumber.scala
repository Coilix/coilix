package dev.coilix.common
package proto

import scala.annotation.StaticAnnotation

/**
 * The number of a field of a case class, or of a case of an enum, in protobuf. The number, not the name, identifies the field
 * on the wire, so a field keeps its number for good: new fields get new numbers, and the number of a removed field is never
 * used again.
 *
 * ```scala
 * final case class InvalidateCache(@ProtoNumber(1) user: UUID, @ProtoNumber(2) reason: String) derives ProtoCodec
 * ```
 *
 * The derivation of [[dev.coilix.common.proto.ProtoCodec]] reads it at compile time and rejects a missing, repeated or
 * reserved number.
 *
 * @param number
 *   the number, from 1 to 536870911, without 19000 to 19999
 */
final class ProtoNumber(val number: Int) extends StaticAnnotation
