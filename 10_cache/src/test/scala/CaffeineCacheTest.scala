package dev.coilix.cache

import cats.effect.Deferred
import cats.effect.IO
import cats.effect.Ref
import cats.effect.testkit.TestControl
import cats.syntax.all.*
import com.github.benmanes.caffeine.cache.RemovalCause
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class CaffeineCacheTest extends CatsEffectSuite {

  private def cached[A](settings: CacheSettings, options: CacheOptions[String, Int] = CacheOptions[String, Int]())(
    body: Cache[String, Int] => IO[A]
  ): IO[A] =
    CaffeineCache.resource("parts", settings, options).use(body)

  private def virtual[A](body: IO[A]): IO[A] = TestControl.executeEmbed(body)

  test("loads a missing key once for concurrent callers") {
    cached(CacheSettings()) { cache =>
      for {
        loads  <- Ref.of[IO, Int](0)
        load    = loads.update(_ + 1) *> IO.sleep(50.millis).as(42)
        values <- List.fill(20)(cache.getOrLoad("brake")(load)).parSequence
        count  <- loads.get
      } yield assertEquals((values.distinct, count), (List(42), 1))
    }
  }

  test("keeps nothing after a failed load, so the next call loads again") {
    cached(CacheSettings()) { cache =>
      for {
        failed <- cache.getOrLoad("brake")(IO.raiseError(IllegalStateException("supplier down"))).attempt
        stored <- cache.get("brake")
        loaded <- cache.getOrLoad("brake")(IO.pure(7))
      } yield {
        assertEquals(failed.left.map(_.getMessage), Left("supplier down"))
        assertEquals((stored, loaded), (None, 7))
      }
    }
  }

  test("gives callers that wait the failure of the load") {
    cached(CacheSettings()) { cache =>
      for {
        loading <- Deferred[IO, Unit]
        leader  <- cache
                     .getOrLoad("brake")(
                       loading.complete(()) *> IO.sleep(50.millis) *> IO.raiseError(IllegalStateException("supplier down"))
                     )
                     .attempt
                     .start
        _       <- loading.get
        waiter  <- cache.getOrLoad("brake")(IO.pure(3)).attempt
        _       <- leader.joinWithNever
      } yield assertEquals(waiter.left.map(_.getMessage), Left("supplier down"))
    }
  }

  test("lets a waiting caller load again when the call that loads is canceled") {
    cached(CacheSettings()) { cache =>
      for {
        loading <- Deferred[IO, Unit]
        leader  <- cache.getOrLoad("brake")(loading.complete(()) *> IO.never).start
        _       <- loading.get
        waiter  <- cache.getOrLoad("brake")(IO.pure(3)).start
        _       <- IO.sleep(20.millis)
        _       <- leader.cancel
        value   <- waiter.joinWithNever
      } yield assertEquals(value, 3)
    }
  }

  test("does not see a value that is still being loaded") {
    cached(CacheSettings()) { cache =>
      for {
        loading <- Deferred[IO, Unit]
        leader  <- cache.getOrLoad("brake")(loading.complete(()) *> IO.sleep(50.millis).as(1)).start
        _       <- loading.get
        pending <- cache.get("brake")
        _       <- leader.joinWithNever
        done    <- cache.get("brake")
      } yield assertEquals((pending, done), (None, Some(1)))
    }
  }

  test("removes a value after its time to live on the clock of cats-effect") {
    virtual(cached(CacheSettings(timeToLive = Some(5.minutes))) { cache =>
      for {
        _      <- cache.put("brake", 1)
        _      <- IO.sleep(4.minutes)
        before <- cache.get("brake")
        _      <- IO.sleep(2.minutes)
        after  <- cache.get("brake")
      } yield assertEquals((before, after), (Some(1), None))
    })
  }

  test("starts the time to live of a loaded value when the load ends") {
    virtual(cached(CacheSettings(timeToLive = Some(5.minutes))) { cache =>
      for {
        _     <- cache.getOrLoad("brake")(IO.sleep(10.minutes).as(1))
        _     <- IO.sleep(4.minutes)
        after <- cache.get("brake")
      } yield assertEquals(after, Some(1))
    })
  }

  test("starts the time to live again on every read with refresh-on-access") {
    virtual(cached(CacheSettings(timeToLive = Some(5.minutes), refreshOnAccess = true)) { cache =>
      for {
        _     <- cache.put("brake", 1)
        _     <- IO.sleep(4.minutes)
        _     <- cache.get("brake")
        _     <- IO.sleep(4.minutes)
        kept  <- cache.get("brake")
        _     <- IO.sleep(6.minutes)
        after <- cache.get("brake")
      } yield assertEquals((kept, after), (Some(1), None))
    })
  }

  test("takes the shorter of the time to live of the value and of the settings") {
    val options = CacheOptions[String, Int](timeToLive = minutes => Some(minutes.minutes))
    virtual(cached(CacheSettings(timeToLive = Some(10.minutes)), options) { cache =>
      for {
        _     <- cache.put("short", 2)
        _     <- cache.put("long", 30)
        _     <- IO.sleep(3.minutes)
        short <- cache.get("short")
        _     <- IO.sleep(8.minutes)
        long  <- cache.get("long")
      } yield assertEquals((short, long), (None, None))
    })
  }

  test("keeps the time to live of the value when it does not prefer the shorter one") {
    val options = CacheOptions[String, Int](timeToLive = minutes => Some(minutes.minutes))
    virtual(cached(CacheSettings(timeToLive = Some(10.minutes), preferShorter = false), options) { cache =>
      for {
        _    <- cache.put("long", 30)
        _    <- IO.sleep(20.minutes)
        long <- cache.get("long")
      } yield assertEquals(long, Some(30))
    })
  }

  test("keeps at most max-size values") {
    cached(CacheSettings(maxSize = Some(2))) { cache =>
      List("a", "b", "c", "d").traverse_(key => cache.put(key, 1)) *> cache.size.map(size => assert(size <= 2, size))
    }
  }

  test("counts hits, misses and loads") {
    cached(CacheSettings()) { cache =>
      for {
        _          <- cache.get("brake")
        _          <- cache.getOrLoad("brake")(IO.pure(1))
        _          <- cache.getOrLoad("brake")(IO.pure(2))
        statistics <- cache.statistics
      } yield {
        assertEquals((statistics.hits, statistics.misses, statistics.loadSuccesses), (1L, 2L, 1L))
        assertEquals(statistics.hitRate, 1.0 / 3)
      }
    }
  }

  test("counts nothing without statistics") {
    cached(CacheSettings(recordStatistics = false)) { cache =>
      cache.get("brake") *> cache.statistics.assertEquals(CacheStatistics.empty)
    }
  }

  test("invalidates single values and all values") {
    cached(CacheSettings()) { cache =>
      for {
        _     <- List("a", "b", "c").traverse_(key => cache.put(key, 1))
        _     <- cache.invalidate("a")
        one   <- cache.get("a")
        left  <- cache.size
        _     <- cache.invalidateAll
        empty <- cache.size
      } yield assertEquals((one, left, empty), (None, 2L, 0L))
    }
  }

  test("tells the listener why values were removed and survives its failures") {
    virtual(Ref.of[IO, List[(String, CacheRemoval)]](Nil).flatMap { removals =>
      val listener: (String, Int, CacheRemoval) => IO[Unit] = (key, _, reason) =>
        if (key == "broken") IO.raiseError(IllegalStateException("listener down")) else removals.update(_ :+ (key -> reason))
      val options = CacheOptions[String, Int]().withRemovalListener(listener)
      cached(CacheSettings(timeToLive = Some(1.minute)), options) { cache =>
        for {
          _ <- cache.put("broken", 0)
          _ <- cache.invalidate("broken")
          _ <- cache.put("brake", 1)
          _ <- cache.put("brake", 2)
          _ <- cache.invalidate("brake")
          _ <- cache.put("oil", 3)
          _ <- IO.sleep(2.minutes)
          _ <- cache.size
          _ <- IO.sleep(1.second)
        } yield ()
      } *> removals.get.map(seen =>
        assertEquals(seen, List("brake" -> CacheRemoval.Replaced, "brake" -> CacheRemoval.Explicit, "oil" -> CacheRemoval.Expired))
      )
    })
  }

  test("maps every removal cause of Caffeine") {
    assertEquals(
      List(RemovalCause.EXPLICIT, RemovalCause.REPLACED, RemovalCause.EXPIRED, RemovalCause.SIZE, RemovalCause.COLLECTED)
        .map(CaffeineCache.removalOf),
      CacheRemoval.values.toList
    )
  }
}
