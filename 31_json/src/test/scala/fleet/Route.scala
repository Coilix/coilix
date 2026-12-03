package dev.coilix.json
package fleet

import dev.coilix.annotation.TypeName

sealed trait Route derives JsonObject

object Route {
  @TypeName("road") case class Road(kilometres: Int) extends Route
  @TypeName(value = "air", aliases = Array("plane")) case object Air extends Route
}
