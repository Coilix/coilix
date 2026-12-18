package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Ref
import cats.syntax.all.*
import dev.coilix.elasticsearch.shipping.Depot
import dev.coilix.elasticsearch.shipping.DepotId
import dev.coilix.elasticsearch.shipping.Shipment
import dev.coilix.elasticsearch.shipping.ShipmentId
import dev.coilix.entity.Change
import dev.coilix.entity.ChangeKind
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityChangeListener
import dev.coilix.entity.RepositoryError
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class RepositoryIntegrationTest extends CatsEffectSuite {

  override def munitIOTimeout: scala.concurrent.duration.Duration = 3.minutes

  private def depot(key: String): Depot = Depot(DepotId.named(key), key)

  private def failed[A](result: Either[RepositoryError, A]): RepositoryError =
    result.left.getOrElse(fail(s"Expected an error, got $result"))

  test("inserts a document once, reads it with its revision, author and index, and refuses to insert it again") {
    ElasticsearchNode.run(List(Depot)).use { run =>
      val gdansk = depot("gdansk")
      for {
        inserted <- run.repository.insert(gdansk).value
        read     <- run.repository.get(gdansk.id)
        again    <- run.repository.insert(gdansk).value
        missing  <- run.repository.get(DepotId.named("nowhere"))
      } yield {
        val stored = read.getOrElse(fail("The inserted document is missing"))
        assertEquals(stored.entity, gdansk)
        assertEquals(inserted.map(_.after.flatMap(_.document.revision)), Right(stored.document.revision))
        assertEquals((stored.document.createdBy, stored.document.index), (Some("tester"), Some(s"${run.prefix}-depot-v1")))
        assertEquals(failed(again), RepositoryError.AlreadyExists("depot", gdansk.id.value))
        assertEquals(missing, None)
      }
    }
  }

  test("lets only one of two updates of the same revision win") {
    ElasticsearchNode.run(List(Depot)).use { run =>
      val gdansk = depot("gdansk")
      for {
        _       <- run.repository.insert(gdansk).value
        stored  <- run.repository.get(gdansk.id).map(_.getOrElse(fail("missing")))
        results <- List("Gdynia", "Sopot").parTraverse(city => run.repository.update(stored.map(_.copy(city = city))).value)
        after   <- run.repository.get(gdansk.id)
      } yield {
        val revision = stored.document.revision.getOrElse(fail("no revision"))
        assertEquals(results.count(_.isRight), 1)
        assertEquals(
          results.collect { case Left(error) => error },
          List(RepositoryError.ConcurrentModification("depot", gdansk.id.value, revision))
        )
        assertEquals(
          after.map(_.entity.city),
          results.collectFirst { case Right(change) => change.after.map(_.entity.city) }.flatten
        )
      }
    }
  }

  test("modifies a document from many fibers at once, reading it again after a conflict") {
    ElasticsearchNode.run(List(Shipment), settings = _.copy(modifyAttempts = 30)).use { run =>
      for {
        id      <- ShipmentId.newId
        _       <- run.repository.insert(Shipment(id, "warsaw", 0)).value
        results <-
          List.fill(8)(run.repository.modify(id)(shipment => shipment.copy(parcels = shipment.parcels + 1)).value).parSequence
        after   <- run.repository.get(id)
      } yield {
        assert(results.forall(_.isRight), results.toString)
        assertEquals(after.map(_.entity.parcels), Some(8))
      }
    }
  }

  test("writes a partitioned document to the index of the month of its identifier and reads it from there") {
    ElasticsearchNode.run(List(Shipment)).use { run =>
      for {
        id       <- ShipmentId.newId
        inserted <- run.repository.insert(Shipment(id, "warsaw", 1)).value
        read     <- run.repository.get(id)
      } yield {
        val month = Shipment.partitioning.suffixOf(id.createdAt.getOrElse(fail("no time"))).getOrElse(fail("no suffix"))
        assertEquals(inserted.map(_.after.flatMap(_.document.index)), Right(Some(s"${run.prefix}-shipment-$month")))
        assertEquals(read.map(_.entity.parcels), Some(1))
      }
    }
  }

  test("deletes a document of the revision read, and tells the listeners about every change") {
    for {
      heard   <- Ref.of[IO, List[ChangeKind]](Nil)
      listener = new EntityChangeListener {
                   override def onChange[E <: Entity](change: Change[E]): IO[Unit] = heard.update(_ :+ change.kind)
                 }
      result  <- ElasticsearchNode.run(List(Depot), List(listener)).use { run =>
                   val gdansk = depot("gdansk")
                   for {
                     _       <- run.repository.insert(gdansk).value
                     _       <- run.repository.modify(gdansk.id)(_.copy(city = "Gdynia")).value
                     stored  <- run.repository.get(gdansk.id).map(_.getOrElse(fail("missing")))
                     deleted <- run.repository.delete(stored).value
                     again   <- run.repository.delete(stored).value
                     after   <- run.repository.get(gdansk.id)
                   } yield (deleted.isRight, failed(again), after)
                 }
      kinds   <- heard.get
    } yield {
      assertEquals(result._1, true)
      assert(result._2.isInstanceOf[RepositoryError.NotFound] || result._2.isInstanceOf[RepositoryError.ConcurrentModification])
      assertEquals(result._3, None)
      assertEquals(kinds, List(ChangeKind.Created, ChangeKind.Updated, ChangeKind.Deleted))
    }
  }

  test("writes in bulk, reporting a document that exists as its own error, and replaces stored documents on upsert") {
    ElasticsearchNode.run(List(Depot), settings = cluster => cluster.copy(bulk = cluster.bulk.copy(maxDocuments = 3))).use { run =>
      val depots = List("a", "b", "c", "d", "e").map(depot)
      for {
        _        <- run.repository.insert(depots.head).value
        inserted <- run.repository.insertAll(depots)
        upserted <- run.repository.upsertAll(depots.map(_.copy(city = "moved")))
        read     <- run.repository.getMany(depots.map(_.id))
      } yield {
        assertEquals(inserted.map(_.result.isRight), List(false, true, true, true, true))
        assertEquals(inserted.head.result.left.toOption, Some(RepositoryError.AlreadyExists("depot", depots.head.id.value)))
        assertEquals(upserted.map(_.result.map(_.kind)), List.fill(5)(Right(ChangeKind.Updated)))
        assertEquals(read.map(_.entity.city), List.fill(5)("moved"))
      }
    }
  }
}
