package dev.coilix.elasticsearch

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.elasticsearch.shipping.Archived
import dev.coilix.elasticsearch.shipping.Carrier
import dev.coilix.elasticsearch.shipping.Pickup
import dev.coilix.elasticsearch.shipping.PickupId
import dev.coilix.elasticsearch.shipping.Routed
import dev.coilix.elasticsearch.shipping.Shipment
import dev.coilix.elasticsearch.shipping.ShipmentId
import dev.coilix.entity.Entity
import dev.coilix.entity.Page
import dev.coilix.entity.PageResult
import dev.coilix.entity.Query
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.Sort
import dev.coilix.entity.SortOrder
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class SearchAllIntegrationTest extends CatsEffectSuite {

  override def munitIOTimeout: scala.concurrent.duration.Duration = 3.minutes

  private val routed = List(Shipment, Pickup)

  private def filled(run: ElasticsearchNode.Run): IO[List[String]] =
    for {
      shipments <- List.fill(3)(ShipmentId.newId).sequence
      pickups   <- List.fill(2)(PickupId.newId).sequence
      elsewhere <- ShipmentId.newId
      _         <- run.repository.insertAll(shipments.map(Shipment(_, "warsaw", 2)))
      _         <- run.repository.insertAll(pickups.map(Pickup(_, "warsaw", "two", "ring at the gate")))
      _         <- run.repository.insertAll(List(Shipment(elsewhere, "gdansk", 1)))
    } yield (shipments ++ pickups).map(_.value)

  private def pages(run: ElasticsearchNode.Run, page: Page): IO[List[Routed]] =
    run.repository.searchAll[Routed](routed, Search(Routed.depot === "warsaw", List(Sort.byId), page)).value.flatMap {
      case Left(error)   => IO.raiseError(RuntimeException(error.toString))
      case Right(result) =>
        val items = result.items.map(_.entity)
        result.next.fold(IO.pure(items))(cursor => pages(run, Page.after(cursor, 2)).map(items ++ _))
    }

  test("searches the documents of several types together, by cursors, each read as its own type") {
    ElasticsearchNode.run(routed).use { run =>
      for {
        ids   <- filled(run)
        found <- pages(run, Page.first(2))
        first <- run.repository.searchAll[Routed](routed, Search(Routed.depot === "warsaw", page = Page.first(2))).value
      } yield {
        assertEquals(found.map(_.id.value), ids.sorted)
        assertEquals(found.map(_.entityType.name).distinct.sorted, List("pickup", "shipment"))
        assertEquals(found.collect { case pickup: Pickup => pickup.note }.distinct, List("ring at the gate"))
        assertEquals(first.map(_.total), Right(5L))
      }
    }
  }

  test("compares a field that all types share and sorts by a field of the framework, also without a common trait") {
    ElasticsearchNode.run(routed).use { run =>
      for {
        ids     <- filled(run)
        matched <- run.repository.searchAll[Entity](routed, Search(Query.Match("depot", "warsaw"))).value
        newest  <- run.repository.searchAll[Entity](
                     routed,
                     Search(Query.All, List(Sort("document.createdAt", SortOrder.Descending)), Page.offset(0, 10))
                   ).value
      } yield {
        assertEquals(matched.map(_.items.map(_.entity.id.value).sorted), Right(ids.sorted))
        assertEquals(newest.map(result => (result.items.size, result.next)), Right((6, None)))
      }
    }
  }

  test("refuses a field that some types lack or map otherwise, no types and types of different clusters") {
    ElasticsearchNode.run(routed).use { run =>
      def refused(search: IO[Either[RepositoryError, PageResult[?]]]): IO[Option[RepositoryError]] = search.map(_.left.toOption)
      for {
        lacking   <- refused(run.repository.searchAll[Entity](List(Shipment, Carrier), Search(Routed.depot === "warsaw")).value)
        different <- refused(
                       run.repository.searchAll[Routed](routed, Search(sort = List(Sort("parcels", SortOrder.Ascending)))).value
                     )
        none      <- refused(run.repository.searchAll[Routed](Nil, Search()).value)
        clusters  <- refused(run.repository.searchAll[Routed](List(Shipment, Archived), Search()).value)
      } yield assertEquals(
        List(lacking, different, none, clusters),
        List(
          Some(RepositoryError.FieldNotShared("depot", List("carrier"))),
          Some(RepositoryError.FieldNotShared("parcels", List("shipment", "pickup"))),
          Some(RepositoryError.NoEntityTypes()),
          Some(RepositoryError.ClustersDiffer(List("shipment", "archived"), List("default", "archive")))
        )
      )
    }
  }
}
