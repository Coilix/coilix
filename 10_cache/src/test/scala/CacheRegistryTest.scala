package dev.coilix.cache

import cats.effect.IO
import munit.CatsEffectSuite

final class CacheRegistryTest extends CatsEffectSuite {

  private val settings = CachesSettings(Map("quiet" -> CacheSettings(recordStatistics = false)))

  test("keeps the open caches, summed for one name, and forgets them when they are closed") {
    val registry = CacheRegistry()
    val caches   = Caches.default(settings, registry)
    val opened   = for {
      first  <- caches.resource[String, Int]("parts")
      second <- caches.resource[String, Int]("parts")
      quiet  <- caches.resource[String, Int]("quiet")
    } yield (first, second, quiet)
    opened.use { (first, second, quiet) =>
      for {
        _    <- first.getOrLoad("brake")(IO.pure(1)) *> first.get("brake")
        _    <- second.getOrLoad("wheel")(IO.pure(2)) *> quiet.put("lamp", 3)
        open <- registry.snapshot
      } yield assertEquals(
        open,
        List(
          CacheSnapshot(
            "parts",
            CacheStatistics(hits = 1, misses = 2, loadSuccesses = 2, loadFailures = 0, evictions = 0),
            2,
            true
          ),
          CacheSnapshot("quiet", CacheStatistics.empty, 1, false)
        )
      )
    } *> registry.snapshot.map(closed => assertEquals(closed, Nil))
  }
}
