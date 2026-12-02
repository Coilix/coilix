package dev.coilix.demo
package workshop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.CacheEvict
import dev.coilix.annotation.Cacheable
import dev.coilix.annotation.Service
import dev.coilix.common.EitherIO
import dev.coilix.demo.access.AccessError
import dev.coilix.demo.vehicle.VehicleRegistry
import dev.coilix.demo.vehicle.Vin
import java.util.concurrent.atomic.AtomicInteger

/**
 * Asks the recall portal of the manufacturer about one vehicle, waiting for its slow answer as blocking work.
 *
 * The details of a vehicle are kept in the cache `recall-details` for the time to live of `coilix.caches.recall-details`; an
 * unknown vehicle is not kept, so it is asked again, and a new bulletin empties the cache.
 */
@Service
final class OemRecallPortal(registry: VehicleRegistry, bulletin: RecallBulletin) extends RecallPortal {
  private val calls = AtomicInteger()

  @Cacheable("recall-details")
  override def details(vin: Vin): EitherIO[AccessError, String] =
    EitherT(IO.blocking {
      val call = calls.incrementAndGet()
      registry.find(vin).toRight(AccessError.UnknownVehicle).map(_ =>
        s"${vin.value}: no open recalls in ${bulletin.issue} (call $call)"
      )
    })

  @CacheEvict(value = "recall-details", allEntries = true)
  override def refresh: IO[Unit] = IO.unit

  override def asked: Int = calls.get
}
