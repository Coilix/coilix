package dev.coilix.common
package id

case class OtherPositionId(value: String) extends AnyVal with Identifier

object OtherPositionId extends DeterministicIdType[OtherPositionId](TypeCode(5)) {

  case class Line(order: String, position: Int) extends Key derives CanonicalKey
}
