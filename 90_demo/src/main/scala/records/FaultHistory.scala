package dev.coilix.demo
package records

import cats.effect.IO
import dev.coilix.annotation.ConditionalOnProperty
import dev.coilix.annotation.Service
import dev.coilix.demo.vehicle.Vin
import dev.coilix.entity.BulkItem
import dev.coilix.entity.EntityRepository
import fs2.Stream

/** The faults read from vehicles over the years. */
@Service
@ConditionalOnProperty(name = "coilix.elasticsearch.clusters.default")
case class FaultHistory(entities: EntityRepository) {

  /** Records the fault codes of a module of the vehicle, written in batches. */
  def record(vin: Vin, module: String, codes: Stream[IO, String]): Stream[IO, BulkItem[FaultRecord]] =
    codes.evalMap(reading(vin, module, _)).through(entities.sink(FaultRecord))

  /** Every fault code of the vehicle, the oldest first, however many there are. */
  def of(vin: Vin): Stream[IO, String] =
    entities
      .stream(FaultRecord, FaultRecord.vehicle === VehicleRecord.idOf(vin), List(FaultRecord.readAt.ascending))
      .map(_.entity.code)

  /** How many times the code was read, in all vehicles. */
  def timesRead(code: String): IO[Long] = entities.count(FaultRecord, FaultRecord.code === code)

  private def reading(vin: Vin, module: String, code: String): IO[FaultRecord] =
    for {
      id  <- FaultRecordId.newIdRoutedBy(VehicleRecord.idOf(vin))
      now <- IO.realTime
    } yield FaultRecord(id, VehicleRecord.idOf(vin), module, code, now.toMillis)
}
