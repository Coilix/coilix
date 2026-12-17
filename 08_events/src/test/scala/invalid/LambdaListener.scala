package dev.coilix.events
package invalid

import cats.effect.IO
import dev.coilix.events.model.Person

object LambdaListener {
  val listener: ApplicationEventListener[Person] = event => IO.unit
}
