package dev.coilix.elasticsearch.testkit

import cats.effect.IO
import dev.coilix.context.ConfigurableApplicationContext
import dev.coilix.elasticsearch.testkit.ElasticsearchTestkit.*
import dev.coilix.entity.Entities
import dev.coilix.entity.EntityType
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite
import munit.Location
import scala.concurrent.duration.Duration
import scala.concurrent.duration.DurationInt

/**
 * A suite whose tests run in a Coilix context with Elasticsearch: one node in a container for the test JVM, and new, empty
 * indexes for each test.
 *
 * ```scala
 * final class OrderDeskTest extends ElasticsearchSuite {
 *   private given CoilixTestSetup = CoilixTestSetup.forApplication[ShopApplication.type]
 *
 *   elasticsearchTest("finds the orders of a shop") {
 *     val desk = bean[OrderDesk]
 *     (desk.open(basket) *> desk.ordersOf(shop)).value.map(orders => assertEquals(orders.map(_.total), Right(1L)))
 *   }
 * }
 * ```
 *
 * A write is visible to searches when it returns. The tests need Docker; `coilixTest` beside them runs without it.
 */
trait ElasticsearchSuite extends CatsEffectSuite with CoilixIOSuite {

  /** The entity types whose indexes the tests get, all registered ones by default; a suite that names its own starts faster. */
  def entityTypes: List[EntityType[?, ?]] = Entities.all

  /** Three minutes, because the first test starts the node and may download its image. */
  override def munitIOTimeout: Duration = 3.minutes

  /** Registers a test that runs `body` in a fresh context built from the given setup, with empty indexes. */
  def elasticsearchTest(name: String)(body: ConfigurableApplicationContext ?=> IO[Any])(using
    setup:    CoilixTestSetup,
    location: Location
  ): Unit =
    elasticsearchTest(name, setup)(body)

  /** Registers a test that runs `body` in a fresh context built from `setup`, with empty indexes. */
  def elasticsearchTest(name: String, setup: CoilixTestSetup)(body: ConfigurableApplicationContext ?=> IO[Any])(using
    location: Location
  ): Unit =
    test(name)(setup.withIORuntime(munitIORuntime).withElasticsearch(entityTypes).use(_.useIO(body)))
}
