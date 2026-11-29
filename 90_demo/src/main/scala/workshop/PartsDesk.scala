package dev.coilix.demo
package workshop

import dev.coilix.annotation.Component
import dev.coilix.demo.vehicle.Vin
import java.util.concurrent.atomic.AtomicReference

/** The vehicles whose parts the parts desk prepares, in the order their check-ins arrived from Kafka. */
@Component
final class PartsDesk {

  private val queued = AtomicReference(List.empty[Vin])

  /** Queues the vehicles of one batch of check-ins. */
  def prepare(vehicles: List[Vin]): Unit = queued.getAndUpdate(_ ++ vehicles): Unit

  /** Every queued vehicle, oldest first. */
  def queue: List[Vin] = queued.get
}
