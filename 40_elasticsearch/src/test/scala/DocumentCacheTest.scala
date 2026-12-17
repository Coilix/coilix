package dev.coilix.elasticsearch

import cats.effect.Deferred
import cats.effect.IO
import cats.effect.Ref
import cats.effect.testkit.TestControl
import dev.coilix.cache.CacheRegistry
import dev.coilix.cache.CacheSettings
import dev.coilix.cache.CachesSettings
import dev.coilix.elasticsearch.shipping.Carrier
import dev.coilix.elasticsearch.shipping.CarrierId
import dev.coilix.elasticsearch.shipping.Depot
import dev.coilix.entity.DocumentInfo
import dev.coilix.entity.EntityCache
import dev.coilix.entity.EntityId
import dev.coilix.entity.Stored
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class DocumentCacheTest extends CatsEffectSuite {

  private def stored(name: String, trucks: Int): Stored[Carrier] =
    Stored(Carrier(CarrierId.ofKey(name), name, trucks), DocumentInfo.empty)

  private val north = stored("north", 1)

  private val south = stored("south", 1)

  private def cached[A](use: DocumentCache[Carrier] => IO[A]): IO[A] =
    EntityCaches
      .resource(List(Carrier, Depot), CachesSettings(), CacheRegistry(), ReplicaBroadcast(None))
      .use(caches => use(caches.of(Carrier).getOrElse(fail("Carrier has no cache"))))

  test("opens caches only for the types that ask for one") {
    EntityCaches.resource(List(Carrier, Depot), CachesSettings(), CacheRegistry(), ReplicaBroadcast(None)).use { caches =>
      IO(assertEquals((caches.of(Carrier).map(_.cache.name), caches.of(Depot)), (Some("entity:carrier"), None)))
    }
  }

  test("takes the size and the time to live from the code unless the configuration gives them") {
    val settings = EntityCaches.settingsOf(EntityCache(100, 10.minutes), CacheSettings(maxSize = Some(5)))
    assertEquals((settings.maxSize, settings.timeToLive), (Some(5), Some(10.minutes)))
  }

  test("reads a document once, and a missing one every time") {
    cached { cache =>
      for {
        reads  <- Ref.of[IO, Int](0)
        found   = cache.get(north.entity.id)(reads.update(_ + 1).as(Some(north)))
        missing = cache.get(south.entity.id)(reads.update(_ + 1).as(None))
        _      <- found *> found
        _      <- missing *> missing
        count  <- reads.get
      } yield assertEquals(count, 3)
    }
  }

  test("reads only the documents it does not keep, and gives them in the order asked for") {
    cached { cache =>
      for {
        asked <- Ref.of[IO, List[List[String]]](Nil)
        read   = (ids: List[EntityId]) => asked.update(_ :+ ids.map(_.value)).as(List(south))
        _     <- cache.get(north.entity.id)(IO.pure(Some(north)))
        both  <- cache.getMany(List(south.entity.id, north.entity.id, CarrierId.ofKey("nowhere")))(read)
        again <- cache.getMany(List(north.entity.id, south.entity.id))(read)
        read  <- asked.get
      } yield {
        assertEquals((both, again), (List(south, north), List(north, south)))
        assertEquals(read, List(List(south.entity.id.value, CarrierId.ofKey("nowhere").value)))
      }
    }
  }

  test("does not keep documents evicted while they were being read") {
    TestControl.executeEmbed(cached { cache =>
      for {
        started <- Deferred[IO, Unit]
        single  <- cache.get(north.entity.id)(IO.sleep(1.second).as(Some(north))).start
        many    <- cache.getMany(List(south.entity.id))(_ => started.complete(()) *> IO.sleep(1.second).as(List(south))).start
        _       <- started.get *> IO.sleep(500.millis)
        _       <- cache.evict(List(north.entity.id.value, south.entity.id.value))
        _       <- single.joinWithNever *> many.joinWithNever
        kept    <- cache.cache.size
        fresh   <- cache.get(north.entity.id)(IO.pure(Some(stored("north", 2))))
      } yield assertEquals((kept, fresh.map(_.entity.trucks)), (0L, Some(2)))
    })
  }
}
