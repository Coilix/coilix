package dev.coilix.entity

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.entity.garage.Invoice
import dev.coilix.entity.garage.OrderId
import dev.coilix.entity.garage.OrderStatus
import dev.coilix.entity.garage.Placed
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

  test("types the results of a search of several types by what the types have in common") {
    val placed: EntityRepository => EitherIO[RepositoryError, PageResult[Placed]] =
      _.searchAll[Placed](List(ServiceOrder), Search(Placed.workshop === "northside"))
    val mixed:  EntityRepository => EitherIO[RepositoryError, PageResult[Entity]] =
      _.searchAll[Entity](List(ServiceOrder, Invoice), Search())
    assertEquals(List(placed, mixed).size, 2)
    assert(
      compileErrors("(_: EntityRepository).searchAll[Placed](List(ServiceOrder, Invoice), Search())").nonEmpty,
      "a type whose entity does not extend the common trait compiles"
    )
  }

  test("tells why a search of several types cannot be made") {
    assertEquals(
      List(
        RepositoryError.NoEntityTypes(),
        RepositoryError.ClustersDiffer(List("service-order", "invoice"), List("default", "archive")),
        RepositoryError.FieldNotShared("status", List("invoice"))
      ).map(_.text.toString),
      List(
        "A search of several entity types names no type",
        "Entity types service-order, invoice are in different clusters default, archive, so one search cannot read them together",
        "Entity types invoice lack the field status or map it differently, so one search cannot use it for all of them"
      )
    )
  }
}
