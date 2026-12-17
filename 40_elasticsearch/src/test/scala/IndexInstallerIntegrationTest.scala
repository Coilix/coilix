package dev.coilix.elasticsearch

import cats.effect.IO
import dev.coilix.elasticsearch.shipping.Depot
import io.circe.Json
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class IndexInstallerIntegrationTest extends CatsEffectSuite {

  override def munitIOTimeout: scala.concurrent.duration.Duration = 3.minutes

  private def indexWith(run: ElasticsearchNode.Run, properties: Json): IO[Unit] = {
    val alias = run.client.indexName(Depot.name)
    run.send(
      RestRequest.json(
        "PUT",
        s"/$alias-v1",
        Json.obj("mappings" -> Json.obj("properties" -> properties), "aliases" -> Json.obj(alias -> Json.obj()))
      )
    ).void
  }

  test("checking reports a type without an index, and installing creates its alias and index") {
    ElasticsearchNode.run(Nil).use { run =>
      for {
        before    <- run.installer.check(Depot).value
        installed <- run.installer.install(Depot).value
        after     <- run.installer.check(Depot).value
        aliases   <- run.send(RestRequest("GET", s"/_alias/${run.client.indexName(Depot.name)}"))
      } yield {
        assertEquals(before, Left(ElasticsearchStartupError.MissingIndex("depot", s"${run.prefix}-depot")))
        assertEquals((installed, after), (Right(()), Right(())))
        assertEquals(aliases.body.asObject.map(_.keys.toList), Some(List(s"${run.prefix}-depot-v1")))
      }
    }
  }

  test("installing adds a field that the index lacks, which checking reported") {
    ElasticsearchNode.run(Nil).use { run =>
      for {
        _         <- indexWith(run, Json.obj("id" -> Json.obj("type" -> Json.fromString("keyword"))))
        before    <- run.installer.check(Depot).value
        installed <- run.installer.install(Depot).value
        after     <- run.installer.check(Depot).value
      } yield {
        assert(before.left.exists(_.isInstanceOf[ElasticsearchStartupError.MissingFields]), before.toString)
        assertEquals((installed, after), (Right(()), Right(())))
      }
    }
  }

  test("installing refuses a changed type, which only a reindex changes, and lists it") {
    ElasticsearchNode.run(Nil).use { run =>
      val keyword = Json.obj("type" -> Json.fromString("keyword"))
      for {
        _       <- indexWith(run, Json.obj("id" -> keyword, "city" -> Json.obj("type" -> Json.fromString("text"))))
        refused <- run.installer.install(Depot).value
      } yield assertEquals(
        refused,
        Left(ElasticsearchStartupError.ConflictingFields(
          "depot",
          s"${run.prefix}-depot",
          List(FieldConflict("city", "type", Some("keyword"), Some("text")))
        ))
      )
    }
  }

  test("checking reports an updatable setting that differs, and installing updates it") {
    ElasticsearchNode.run(Nil).use { run =>
      val shorter = Json.obj("city" -> Json.obj("type" -> Json.fromString("keyword"), "ignore_above" -> Json.fromInt(10)))
      for {
        _         <- run.installer.install(Depot).value
        _         <- run.send(RestRequest.json("PUT", s"/${run.client.indexName(Depot.name)}/_mapping", Json.obj("properties" -> shorter)))
        before    <- run.installer.check(Depot).value
        installed <- run.installer.install(Depot).value
        after     <- run.installer.check(Depot).value
      } yield {
        assert(before.left.exists(_.isInstanceOf[ElasticsearchStartupError.OutdatedFields]), before.toString)
        assertEquals((installed, after), (Right(()), Right(())))
      }
    }
  }
}
