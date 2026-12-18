package com.example
package entities

import dev.coilix.entity.Entity
import dev.coilix.entity.SearchField

trait Stocked extends Entity {
  def sku: String
}

object Stocked {
  val sku: SearchField[String] = SearchField("sku")
}
