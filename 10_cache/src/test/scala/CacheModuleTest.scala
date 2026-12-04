package dev.coilix.cache

import cats.effect.IO
import com.typesafe.config.ConfigFactory
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.context.CoilixModules
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class CacheModuleTest extends CatsEffectSuite with CoilixIOSuite {
  private val setup = CoilixTestSetup.forPackages("dev.coilix.cache.nothing")

  test("reads the settings of named caches from coilix.caches") {
    val environment = Environment.of(
      TypesafeConfigTree(
        ConfigFactory.parseString("coilix.caches.tokens { time-to-live = 5m, max-size = 100, refresh-on-access = true }")
      )
    )
    assertEquals(
      CachesSettings.from(environment).of("tokens"),
      CacheSettings(timeToLive = Some(5.minutes), refreshOnAccess = true, maxSize = Some(100))
    )
  }

  coilixTest("gives a cache that the configuration does not name the default settings", setup) {
    IO(assertEquals(bean[Caches].settings.of("parts"), CacheSettings()))
  }

  coilixTest(
    "creates a working cache by name with the settings of the context",
    setup.withProperties("coilix.caches.parts.time-to-live" -> "1m", "coilix.caches.parts.max-size" -> "10")
  ) {
    assertEquals(bean[Caches].settings.of("parts").timeToLive, Some(1.minute))
    assertEquals(bean[Caches].settings.of("parts").maxSize.map(_ + 1), Some(11))
    bean[Caches].resource[String, Int]("parts").use(cache => cache.put("brake", 1) *> cache.get("brake")).assertEquals(Some(1))
  }

  test("names the module cache") {
    assertEquals(CoilixModules.keyOf(CacheModule), Some("cache"))
  }
}
