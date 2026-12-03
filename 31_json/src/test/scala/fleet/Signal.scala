package dev.coilix.json
package fleet

import dev.coilix.annotation.Discriminator

sealed trait Signal derives JsonObject {
  @Discriminator("event") def name: String
}

object Signal {
  case class Opened(door: Int) extends Signal {
    final val name = "door-opened"
  }

  case object Locked extends Signal {
    final val name = "locked"
  }
}
