package dev.coilix.graphql
package workshop

import dev.coilix.annotation.Discriminator

@Discriminator("type")
sealed trait Signal

object Signal {
  case class Beep(volume: Int) extends Signal

  case class Blink(times: Int) extends Signal
}
