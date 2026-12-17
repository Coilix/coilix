package dev.coilix.entity

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.entity.garage.OrderId
import dev.coilix.entity.garage.OrderStatus
import dev.coilix.entity.garage.ServiceOrder
import java.time.Instant
import munit.FunSuite

final class EntityRepositoryTest extends FunSuite {

  private val order = ServiceOrder(OrderId("o"), "northside", None, OrderStatus.Open, Instant.EPOCH)

  test("types the results by the entity of the identifier, of the entity or of the named type") {
    val read:     EntityRepository => IO[Option[Stored[ServiceOrder]]]                = _.get(OrderId("o"))
    val many:     EntityRepository => IO[List[Stored[ServiceOrder]]]                  = _.getMany(List(OrderId("o"), OrderId("p")))
    val inserted: EntityRepository => EitherIO[RepositoryError, Change[ServiceOrder]] = _.insert(order)
    val modified: EntityRepository => EitherIO[RepositoryError, Change[ServiceOrder]] =
      _.modify(OrderId("o"))(_.copy(workshop = "southside"))
    val updated:  EntityRepository => EitherIO[RepositoryError, Change[ServiceOrder]] =
      _.update(Stored(order, DocumentInfo.empty))
    val found:    EntityRepository => EitherIO[RepositoryError, PageResult[ServiceOrder]] =
      _.search(ServiceOrder, Search(ServiceOrder.status === OrderStatus.Open))
    val streamed: EntityRepository => fs2.Stream[IO, Stored[ServiceOrder]]            = _.stream(ServiceOrder, Query.All)
    val written:  EntityRepository => IO[List[BulkItem[ServiceOrder]]]                = _.insertAll(List(order))
    assertEquals(List(read, many, inserted, modified, updated, found, streamed, written).size, 8)
  }
}
