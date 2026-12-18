package dev.coilix.elasticsearch
package shipping

import dev.coilix.entity.Entity
import dev.coilix.entity.SearchField

trait Routed extends Entity {
  def depot: String
}

object Routed {
  val depot: SearchField[String] = SearchField("depot")
}
