package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Service
import dev.coilix.cache.Cache
import dev.coilix.concurrency.BlockingExecutor
import dev.coilix.concurrency.CoilixIO.*
import dev.coilix.demo.vehicle.Vehicle
import dev.coilix.demo.vehicle.VehicleRegistry
import dev.coilix.demo.vehicle.Vin

/**
 * Asks the manufacturer portal about open recalls of every vehicle at once, written with cats-effect `IO`.
 *
 * The checks run on the compute pool of the concurrency module, the only compute pool of the workshop. Each portal call waits
 * for the network, so it runs on the [[dev.coilix.concurrency.BlockingExecutor]] through `IO.onBlockingExecutor`. The
 * [[dev.coilix.demo.workshop.RecallBulletin]] comes from an `IO` bean of [[dev.coilix.demo.workshop.PortalConfiguration]].
 *
 * The answers of the portal are kept in the cache `recall-answers` for the time to live of `coilix.caches.recall-answers`, so
 * the portal is asked about a vehicle once in that time, even when several checks run at once.
 */
@Service
final class RecallCheck(
  registry: VehicleRegistry,
  bulletin: RecallBulletin,
  blocking: BlockingExecutor,
  answers:  Cache[Vin, String]
) {
  private given BlockingExecutor = blocking

  /** One line per vehicle with its open recalls and the thread that asked the portal. */
  def openRecalls: IO[List[String]] =
    registry.all.parTraverse(vehicle => answers.getOrLoad(vehicle.vin)(IO.onBlockingExecutor(askPortal(vehicle))))

  private def askPortal(vehicle: Vehicle): String =
    s"${vehicle.vin.value}: no open recalls in bulletin ${bulletin.issue} (asked on ${Thread.currentThread.getName})"
}
