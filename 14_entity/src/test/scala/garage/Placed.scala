package dev.coilix.entity
package garage

import java.time.Instant

trait Placed extends Entity {
  def workshop: String

  def placedAt: Instant
}

object Placed {
  val workshop: SearchField[String] = SearchField("workshop")
}
