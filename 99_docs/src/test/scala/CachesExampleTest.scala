package com.example

import dev.coilix.cache.CacheSettings
import dev.coilix.cache.CachesSettings
import dev.coilix.config.ConfigError.orThrow
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.config.YamlConfigFormat
import java.nio.file.Paths
import scala.concurrent.duration.DurationInt

class CachesExampleTest extends munit.FunSuite {

  private val resources = Paths.get(sys.props.getOrElse("coilix.docs.resources", "99_docs/examples/next/resources"))

  test("the guide configuration sets the time to live and the size of the rates cache") {
    val url = resources.resolve("guides/caches/application.yaml").toUri.toURL
    assertEquals(
      CachesSettings.from(Environment.of(TypesafeConfigTree(YamlConfigFormat().parse(url).orThrow))),
      CachesSettings(Map("rates" -> CacheSettings(timeToLive = Some(10.minutes), maxSize = Some(1000))))
    )
  }
}
