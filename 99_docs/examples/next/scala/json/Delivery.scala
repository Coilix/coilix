package com.example
package json

import dev.coilix.json.JsonObject

sealed trait Delivery derives JsonObject

object Delivery {
  final case class Courier(address: String) extends Delivery

  case object Pickup extends Delivery
}
