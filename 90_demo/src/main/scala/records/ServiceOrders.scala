package dev.coilix.demo
package records

import cats.data.EitherT
import cats.syntax.all.*
import dev.coilix.annotation.ConditionalOnProperty
import dev.coilix.annotation.Service
import dev.coilix.common.EitherIO
import dev.coilix.demo.workshop.WorkshopProperties
import dev.coilix.entity.Cursor
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.Page
import dev.coilix.entity.PageResult
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.SequenceScope
import dev.coilix.entity.Sequences

/** The service orders of the workshop. */
@Service
@ConditionalOnProperty(name = "coilix.elasticsearch.clusters.default")
case class ServiceOrders(entities: EntityRepository, sequences: Sequences, properties: WorkshopProperties) {

  private given SequenceScope = SequenceScope.tenant(properties.name)

  /** Opens an order with the next number of the workshop. */
  def open(vehicle: VehicleRecordId, complaint: String, fleet: Option[String] = None): EitherIO[RepositoryError, ServiceOrder] =
    for {
      id     <- EitherT.liftF(ServiceOrderId.newIdRoutedBy(vehicle))
      number <- EitherT.liftF(sequences.next(ServiceOrderNumbers))
      order   =
        ServiceOrder(id, number, vehicle, properties.name, fleet, complaint, None, ServiceOrderStatus.Open, Nil)
      _      <- entities.insert(order)
    } yield order

  /** Adds a line; lines added at the same time by two mechanics are both kept. */
  def add(id: ServiceOrderId, line: ServiceOrderLine): EitherIO[RepositoryError, Unit] =
    entities.modify(id)(_.add(line)).void

  /** Completes the order. */
  def complete(id: ServiceOrderId): EitherIO[RepositoryError, Unit] =
    entities.modify(id)(_.completed).void

  /** A page of the open orders, the latest number first, after the cursor of the page before. */
  def open(after: Option[Cursor], size: Int): EitherIO[RepositoryError, PageResult[ServiceOrder]] =
    entities.search(
      ServiceOrder,
      Search(ServiceOrder.openIn(properties.name), List(ServiceOrder.number.descending), Page.First(size, after))
    )

  /** The orders whose complaint matches the words of `text`. */
  def about(text: String): EitherIO[RepositoryError, PageResult[ServiceOrder]] =
    entities.search(ServiceOrder, Search(ServiceOrder.complaint.matches(text)))
}
