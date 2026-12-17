package com.example
package events

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.events.ApplicationEventListener
import java.util.concurrent.atomic.AtomicReference

@Component
final class LoyaltyProgram extends ApplicationEventListener[OrderPlaced] {
  private val points = AtomicReference(Map.empty[String, Int])

  def pointsOf(placedBy: String): Int = points.get.getOrElse(placedBy, 0)

  override def onEvent(event: OrderPlaced): IO[Unit] = {
    val earned = event.total.toInt / 10
    IO(points.updateAndGet(all => all.updated(event.placedBy, all.getOrElse(event.placedBy, 0) + earned))).void
  }
}
