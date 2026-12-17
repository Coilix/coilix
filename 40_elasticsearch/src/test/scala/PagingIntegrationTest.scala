package dev.coilix.elasticsearch

import cats.effect.IO
import dev.coilix.elasticsearch.shipping.Shipment
import dev.coilix.elasticsearch.shipping.ShipmentId
import dev.coilix.entity.FieldValue
import dev.coilix.entity.Page
import dev.coilix.entity.Query
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.Sort
import dev.coilix.entity.SortOrder
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class PagingIntegrationTest extends CatsEffectSuite {

  override def munitIOTimeout: scala.concurrent.duration.Duration = 3.minutes

  private val count = 23

  /** Shipments that all have the same depot, so that only the identifier orders them. */
  private def inserted(run: ElasticsearchNode.Run): IO[List[ShipmentId]] =
    List.fill(count)(ShipmentId.newId).sequence.flatMap { ids =>
      run.repository.insertAll(ids.map(Shipment(_, "warsaw", 1))).as(ids)
    }

  private val byDepot = List(Sort("depot", SortOrder.Ascending))

  private def pages(run: ElasticsearchNode.Run, page: Page): IO[List[ShipmentId]] =
    run.repository.search(Shipment, Search(Query.All, byDepot, page)).value.flatMap {
      case Left(error)   => IO.raiseError(RuntimeException(error.toString))
      case Right(result) =>
        val ids = result.items.map(_.entity.id)
        result.next.fold(IO.pure(ids))(cursor => pages(run, Page.after(cursor, 5)).map(ids ++ _))
    }

  test("goes through every document by cursors without skipping or repeating any, even when their sort values tie") {
    ElasticsearchNode.run(List(Shipment)).use { run =>
      for {
        ids   <- inserted(run)
        found <- pages(run, Page.first(5))
        total <- run.repository.count(Shipment, Query.Term("depot", FieldValue.Text("warsaw")))
      } yield {
        assertEquals(found.size, count)
        assertEquals(found.toSet, ids.toSet)
        assertEquals(total, count.toLong)
      }
    }
  }

  test("reads pages by offset with the total, and refuses pages beyond the window") {
    ElasticsearchNode.run(List(Shipment)).use { run =>
      for {
        _      <- inserted(run)
        page   <- run.repository.search(Shipment, Search(Query.All, Nil, Page.offset(20, 10))).value
        deeper <- run.repository.search(Shipment, Search(Query.All, Nil, Page.offset(Page.MaxWindow, 1))).value
      } yield {
        assertEquals(page.map(result => (result.items.size, result.total, result.next)), Right((3, count.toLong, None)))
        assert(deeper.left.exists(_.isInstanceOf[RepositoryError.PageTooDeep]), deeper.toString)
      }
    }
  }

  test("streams every document in batches and closes its point in time, also when the stream is cut short") {
    ElasticsearchNode.run(List(Shipment), settings = cluster => cluster.copy(stream = cluster.stream.copy(batchSize = 4))).use {
      run =>
        val openContexts =
          run.send(RestRequest("GET", "/_nodes/stats/indices/search")).map { response =>
            response.cursor.downField("nodes").focus.flatMap(_.asObject).toList.flatMap(_.values)
              .flatMap(_.hcursor.downField("indices").downField("search").downField("open_contexts").as[Long].toOption).sum
          }
        for {
          ids  <- inserted(run)
          all  <- run.repository.stream(Shipment, Query.All, byDepot).compile.toList
          some <- run.repository.stream(Shipment, Query.All).take(5).compile.toList
          _    <- IO.sleep(200.millis)
          open <- openContexts
        } yield {
          assertEquals(all.map(_.entity.id).toSet, ids.toSet)
          assertEquals(all.size, count)
          assertEquals(some.size, 5)
          assertEquals(open, 0L)
        }
    }
  }
}
