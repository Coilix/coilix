package dev.coilix.elasticsearch

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.cache.CacheRegistry
import dev.coilix.cache.CachesSettings
import dev.coilix.cluster.InMemoryClusterNetwork
import dev.coilix.context.ConfigurableApplicationContext
import dev.coilix.elasticsearch.shipping.Carrier
import dev.coilix.elasticsearch.shipping.CarrierId
import dev.coilix.elasticsearch.shipping.LabelNumbers
import dev.coilix.entity.AccessHierarchy
import dev.coilix.entity.EntityActor
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.SequenceScope
import dev.coilix.entity.Sequences
import dev.coilix.entity.SystemSequences
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class ElasticsearchModuleIntegrationTest extends CatsEffectSuite with CoilixIOSuite {

  override def munitIOTimeout: scala.concurrent.duration.Duration = 3.minutes

  private given SequenceScope = SequenceScope.global

  private val north = Carrier(CarrierId.named("north"), "north", 1)

  private def setup(prefix: String): CoilixTestSetup =
    CoilixTestSetup
      .forPackages("dev.coilix.elasticsearch.nothing")
      .withProperties(
        "coilix.elasticsearch.clusters.default.uris.0"  -> ElasticsearchNode.uri,
        "coilix.elasticsearch.clusters.default.prefix"  -> prefix,
        "coilix.elasticsearch.clusters.default.refresh" -> "wait-for"
      )
      .withIORuntime(munitIORuntime)

  private def replica(prefix: String, network: InMemoryClusterNetwork, index: Int): CoilixTestSetup =
    setup(prefix)
      .withProperties(
        "coilix.elasticsearch.install-on-start" -> "true",
        "coilix.cluster.identity"               -> "static",
        "coilix.cluster.replicas"               -> "2",
        "coilix.cluster.replica-index"          -> index.toString,
        "coilix.cluster.transport"              -> "in-memory"
      )
      .addBean[InMemoryClusterNetwork](network)

  private def twoReplicas[A](use: (ConfigurableApplicationContext, ConfigurableApplicationContext) => IO[A]): IO[A] =
    ElasticsearchNode.run(Nil).use { run =>
      InMemoryClusterNetwork.create.flatMap { network =>
        (replica(run.prefix, network, 0).resource, replica(run.prefix, network, 1).resource).tupled.use(use.tupled)
      }
    }

  private def kept(context: ConfigurableApplicationContext): IO[Long] =
    context.getBean[EntityCaches].of(Carrier).fold(IO.raiseError(RuntimeException("no cache")))(_.cache.size)

  test("a write of one replica removes the document from the caches of both") {
    twoReplicas { (first, second) =>
      val writer = first.getBean[EntityRepository]
      val reader = second.getBean[EntityRepository]
      for {
        _        <- writer.insert(north).value
        _        <- writer.get(north.id) *> reader.get(north.id)
        before   <- (kept(first), kept(second)).tupled
        modified <- writer.modify(north.id)(_.copy(trucks = 2)).value
        after    <- (kept(first), kept(second)).tupled
        changed  <- reader.getMany(List(north.id))
        upserted <- writer.upsertAll(List(north.copy(trucks = 3)))
        bulk     <- reader.get(north.id)
        deleted  <- bulk.traverse(stored => writer.delete(stored).value)
        gone     <- reader.get(north.id)
      } yield {
        assertEquals((before, after), ((1L, 1L), (0L, 0L)))
        assert(modified.isRight && upserted.forall(_.result.isRight) && deleted.exists(_.isRight), s"$modified $upserted $deleted")
        assertEquals((changed.map(_.entity.trucks), bulk.map(_.entity.trucks), gone), (List(2), Some(3), None))
      }
    }
  }

  test("a reset of a sequence by one replica drops the numbers that the other took in advance") {
    twoReplicas { (first, second) =>
      val numbers = second.getBean[Sequences]
      for {
        before <- numbers.next(LabelNumbers)
        _      <- first.getBean[SystemSequences].reset(LabelNumbers, 1000)
        after  <- numbers.next(LabelNumbers)
      } yield assertEquals((before, after), (1L, 1001L))
    }
  }

  test("does not start without the indexes of entity types and sequences, and lists them all") {
    ElasticsearchNode.run(Nil).use { run =>
      setup(run.prefix).resource.use_.attempt.map { started =>
        val failures = List.unfold(started.left.toOption)(_.map(error => (error.getMessage, Option(error.getCause))))
        assert(
          failures.exists(_.contains(s"Entity type carrier has no index behind the alias ${run.prefix}-carrier")),
          failures.toString
        )
        assert(failures.exists(_.contains(s"has no index ${run.prefix}-sequences")), failures.toString)
      }
    }
  }

  test("modifies the current document although the cache holds an old one") {
    ElasticsearchNode.run(List(Carrier)).use { run =>
      EntityCaches.resource(List(Carrier), CachesSettings(), CacheRegistry(), ReplicaBroadcast(None)).use { caches =>
        val cached = ElasticsearchEntityRepository(run.clients, AccessHierarchy.flat, EntityActor.none, Nil, caches)
        for {
          _        <- run.repository.insert(north).value
          _        <- cached.get(north.id)
          _        <- run.repository.modify(north.id)(_.copy(trucks = 10)).value
          stale    <- cached.get(north.id)
          modified <- cached.modify(north.id)(carrier => carrier.copy(trucks = carrier.trucks + 1)).value
          after    <- cached.get(north.id)
        } yield {
          assertEquals(stale.map(_.entity.trucks), Some(1))
          assert(modified.isRight, modified.toString)
          assertEquals(after.map(_.entity.trucks), Some(11))
        }
      }
    }
  }
}
