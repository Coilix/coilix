package dev.coilix.graphql
package workshop

sealed trait Lift

object Lift {
  case class Raised(height: Int) extends Lift

  case object Lowered extends Lift
}
