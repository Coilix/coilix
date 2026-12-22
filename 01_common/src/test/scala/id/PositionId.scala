package dev.coilix.common
package id

case class PositionId(value: String) extends AnyVal with Identifier

object PositionId extends DeterministicIdType[PositionId](TypeCode(4)) {

  case class Line(order: String, position: Int) extends Key derives CanonicalKey

  case class OnLine(line: LineId, position: Int) extends Key derives CanonicalKey {
    override def routedBy: Option[Bucket] = Some(Bucket.of(line))
  }

  case class Labelled(order: String, position: Int) extends Key derives CanonicalKey
}
