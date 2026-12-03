package dev.coilix.json
package fleet

import dev.coilix.annotation.Discriminator

@Discriminator("type")
sealed trait Charger derives JsonObject

object Charger {
  case class Wallbox(kilowatts: Int) extends Charger
  case class Station(name: String, plugs: List[String]) extends Charger
  case object Portable extends Charger
}
