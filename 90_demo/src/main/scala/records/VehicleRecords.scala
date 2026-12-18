package dev.coilix.demo
package records

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.ConditionalOnProperty
import dev.coilix.annotation.Service
import dev.coilix.common.EitherIO
import dev.coilix.demo.vehicle.Vin
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.EntityType
import dev.coilix.entity.Page
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.Sort

/** Keeps a record of every vehicle the workshop has seen. */
@Service
@ConditionalOnProperty(name = "coilix.elasticsearch.clusters.default")
case class VehicleRecords(entities: EntityRepository) {

  /** The record of the vehicle, read from the cache when it is there. */
  def find(vin: Vin): IO[Option[VehicleRecord]] =
    entities.get(VehicleRecord.idOf(vin)).map(_.map(_.entity))

  /** The record of the vehicle, made when there is none; a record made by another replica at the same time is used. */
  def register(vin: Vin, model: String): EitherIO[RepositoryError, VehicleRecord] = {
    val record = VehicleRecord.of(vin, model)
    entities.insert(record).as(record).recoverWith {
      case error: RepositoryError.AlreadyExists =>
        EitherT.fromOptionF(find(vin), error)
    }
  }

  /** The service orders and faults of the vehicle in one list, the oldest first, searched together in one request. */
  def history(vin: Vin): EitherIO[RepositoryError, List[VehicleEntry]] =
    entities.searchAll[VehicleEntry](VehicleRecords.entryTypes, VehicleRecords.historyOf(vin)).map(_.items.map(_.entity))

  /** Notes the address of the repair manual. */
  def noteManual(vin: Vin, address: String): EitherIO[RepositoryError, Unit] =
    entities.modify(VehicleRecord.idOf(vin))(_.copy(manual = Some(address))).void
}

/** What the history of a vehicle reads. */
object VehicleRecords {

  /** The types of the documents about a vehicle. */
  val entryTypes: List[EntityType[? <: VehicleEntry, ?]] = List(ServiceOrder, FaultRecord)

  /** The search of the first documents about the vehicle, the oldest first by their time-ordered identifiers. */
  def historyOf(vin: Vin): Search = Search(VehicleEntry.vehicle === VehicleRecord.idOf(vin), List(Sort.byId), Page.first(100))
}
