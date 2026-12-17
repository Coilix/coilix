package dev.coilix.elasticsearch.testkit

import dev.coilix.elasticsearch.ElasticsearchClients
import dev.coilix.elasticsearch.RequestLabels
import dev.coilix.elasticsearch.RestRequest
import dev.coilix.elasticsearch.testkit.ElasticsearchTestkit.*
import dev.coilix.elasticsearch.testkit.garden.Plant
import dev.coilix.elasticsearch.testkit.garden.PlantId
import dev.coilix.elasticsearch.testkit.garden.Watering
import dev.coilix.elasticsearch.testkit.garden.WateringId
import dev.coilix.entity.EntityRepository
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite
import scala.concurrent.duration.Duration
import scala.concurrent.duration.DurationInt

final class ElasticsearchTestkitTest extends CatsEffectSuite with CoilixIOSuite {

  override def munitIOTimeout: Duration = 3.minutes

  private val setup = CoilixTestSetup.forPackages("dev.coilix.elasticsearch.testkit.nothing")

  test("uses the image that the build of Coilix tests with") {
    assertEquals(sys.props.get(ElasticsearchTestNode.ImageProperty), Some(ElasticsearchTestNode.DefaultImage))
  }

  test("installs only the named types, and refuses a write of another one instead of guessing its fields") {
    setup.withIORuntime(munitIORuntime).withElasticsearch(List(Watering)).use(_.useIO {
      val entities = bean[EntityRepository]
      for {
        watering <- WateringId.newId
        written  <- entities.insert(Watering(watering, 5)).value
        plant    <- PlantId.newId
        refused  <- entities.insert(Plant(plant, "fern")).value.attempt
      } yield assert(written.isRight && refused.isLeft, s"$written $refused")
    })
  }

  test("removes the indexes and templates of a run and leaves those of another") {
    ElasticsearchTestRun.resource(List("telemetry")).use { observer =>
      def status(path: String) =
        observer.clients
          .client(ElasticsearchClients.Default)
          .read(RequestLabels.raw("test"))(RestRequest("GET", path))
          .map(_.status)
      for {
        _      <- observer.install(List(Plant, Watering), Nil)
        prefix <- ElasticsearchTestRun.resource(List("telemetry")).use(run =>
                    run.install(List(Plant, Watering), Nil).as(run.prefix)
                  )
        gone   <- status(s"/$prefix-plant-v1")
        left   <- status(s"/${observer.prefix}-plant-v1")
        lost   <- status(s"/_index_template/$prefix-watering")
      } yield assertEquals((gone, left, lost), (404, 200, 404))
    }
  }
}
