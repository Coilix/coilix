package com.example
package events

import cats.effect.IO
import dev.coilix.annotation.Service
import dev.coilix.events.EventPublisher

@Service
final class Checkout(events: EventPublisher) {
  def place(orderId: String, placedBy: String, total: BigDecimal): IO[Unit] =
    events.publish(OrderPlaced(orderId, placedBy, total))
}
