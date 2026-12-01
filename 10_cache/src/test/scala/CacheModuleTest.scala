package dev.coilix.cache

import cats.effect.IO
import com.typesafe.config.ConfigFactory
import dev.coilix.config.ComponentProvider
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.context.ApplicationContextBuilder
import dev.coilix.context.BeanDefinitionFactory
import dev.coilix.context.ContextError
import dev.coilix.context.RegisteredBean
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class CacheModuleTest extends CatsEffectSuite {
  private given ComponentProvider = ComponentProvider.builtIn

  private def caches(config: String): IO[Caches] = {
    val environment = Environment.of(TypesafeConfigTree(ConfigFactory.parseString(config)))
    ContextError
      .raised(
        ApplicationContextBuilder.default.create(
          CacheModule().components.flatMap(BeanDefinitionFactory.default.create),
          List(RegisteredBean.of[Environment]("environment", environment)),
          None
        )
      )
      .use(context => IO.pure(context.getBean[Caches]))
  }

  test("reads the settings of named caches from coilix.caches") {
    caches("coilix.caches.tokens { time-to-live = 5m, max-size = 100, refresh-on-access = true }").map { found =>
      assertEquals(
        found.settings.of("tokens"),
        CacheSettings(timeToLive = Some(5.minutes), refreshOnAccess = true, maxSize = Some(100))
      )
    }
  }

  test("gives a cache that the configuration does not name the default settings") {
    caches("").map(found => assertEquals(found.settings.of("parts"), CacheSettings()))
  }

  test("creates a working cache by name") {
    caches("coilix.caches.parts.max-size = 10").flatMap(
      _.resource[String, Int]("parts").use(cache => cache.put("brake", 1) *> cache.get("brake")).assertEquals(Some(1))
    )
  }

  test("names the module cache") {
    assertEquals(CacheModule().name, "cache")
  }
}
