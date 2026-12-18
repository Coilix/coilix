package dev.coilix.demo
package records

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Component
import dev.coilix.annotation.ConditionalOnProperty
import dev.coilix.annotation.Slf4s
import dev.coilix.boot.ApplicationArguments
import dev.coilix.boot.IOApplicationRunner
import dev.coilix.common.EitherIO
import dev.coilix.demo.vehicle.Vehicle
import dev.coilix.demo.vehicle.VehicleRegistry
import dev.coilix.entity.RepositoryError
import fs2.Stream

/** Puts the vehicles of the shift into the records when the demo starts, with a service order and the faults of each. */
@Component
@ConditionalOnProperty(name = "coilix.elasticsearch.clusters.default")
@Slf4s
case class RecordsIntake(registry: VehicleRegistry, records: VehicleRecords, orders: ServiceOrders, faults: FaultHistory)
    extends IOApplicationRunner {

  override def run(arguments: ApplicationArguments): IO[Unit] =
    registry.all.traverse(takeIn).value.flatMap {
      case Left(error)  => logF.warn(s"The records are incomplete: ${error.text}")
      case Right(lines) => lines.traverse_(line => logF.info(line))
    }

  private def takeIn(vehicle: Vehicle): EitherIO[RepositoryError, String] =
    for {
      record <- records.register(vehicle.vin, vehicle.model)
      order  <- orders.open(record.id, s"${vehicle.model} loses power when the engine is cold")
      _      <- orders.add(order.id, ServiceOrderLine("spark plug", 4, BigDecimal(12)))
      _      <- orders.complete(order.id)
      _      <- EitherT.liftF(faults.record(vehicle.vin, "engine", Stream("P0301", "P0420")).compile.drain)
      codes  <- EitherT.liftF(faults.of(vehicle.vin).compile.toList)
      kept   <- records.history(vehicle.vin)
    } yield s"${record.model} ${record.vin.value}: order ${order.number}, ${codes.size} faults, ${kept.size} entries on record"
}
