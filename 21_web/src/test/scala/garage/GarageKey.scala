package dev.coilix.web
package garage

import dev.coilix.security.Credentials

/** The key of a garage bay, from the `X-Garage-Key` header. */
case class GarageKey(key: String) extends Credentials {
  override def toString: String = "GarageKey(***)"
}
