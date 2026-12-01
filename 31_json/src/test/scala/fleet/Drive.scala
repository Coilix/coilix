package dev.coilix.json
package fleet

sealed trait Drive derives JsonObject

object Drive {
  case class Combustion(litres: Double) extends Drive

  case class Battery(range: Int, fast: Option[Boolean]) extends Drive

  case object Towed extends Drive
}
