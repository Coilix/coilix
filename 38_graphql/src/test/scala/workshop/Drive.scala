package dev.coilix.graphql
package workshop

import dev.coilix.annotation.TypeName

sealed trait Drive derives InputObject, OutputObject

object Drive {
  case class Combustion(litres: Double) extends Drive

  @TypeName("electric")
  case class Battery(range: Int, fast: Option[Boolean]) extends Drive
}
