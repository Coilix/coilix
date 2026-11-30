package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.processing.BatchContext
import dev.coilix.processing.BatchProcessor
import dev.coilix.processing.BatchResult
import dev.coilix.processing.Batching
import dev.coilix.processing.Shard
import dev.coilix.processing.annotation.Processor
import fs2.Stream
import scala.concurrent.duration.DurationInt

/**
 * Uploads the vehicles of the fleet to the [[dev.coilix.demo.workshop.FleetRegistry]] of the manufacturer in batches of up to
 * five vehicles, or whatever has come within half a second.
 *
 * @param properties
 *   the fleet of the workshop
 * @param registry
 *   the registry that takes the uploads
 */
@Processor
case class FleetRegistryUpload(properties: WorkshopProperties, registry: FleetRegistry) extends BatchProcessor[VehicleSettings] {

  override val id: WorkshopProcessor = WorkshopProcessor.FleetRegistryUpload

  override def source(shard: Shard): Stream[IO, VehicleSettings] = Stream.emits(properties.vehicles)

  override def batching: Batching = Batching(maxSize = 5, maxWait = 500.millis)

  override def elementId(vehicle: VehicleSettings): String = vehicle.vin.value

  override def process(vehicles: List[VehicleSettings], context: BatchContext): IO[BatchResult[VehicleSettings]] =
    registry.upload(vehicles.map(_.vin)).as(BatchResult.succeeded)
}
