package com.example

import dev.coilix.cache.CachesSettings
import dev.coilix.config.ConfigError.orThrow
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.config.YamlConfigFormat
import dev.coilix.elasticsearch.ElasticsearchSettings
import java.nio.file.Paths

class EntitiesExampleTest extends munit.FunSuite {

  private val resources = Paths.get(sys.props.getOrElse("coilix.docs.resources", "99_docs/examples/next/resources"))

  test("the guide configuration names the cluster, its credentials and the size of the cache of products") {
    val url         = resources.resolve("guides/entities/application.yaml").toUri.toURL
    val environment = Environment.of(TypesafeConfigTree(YamlConfigFormat().parse(url).orThrow))
    val settings    = ElasticsearchSettings.from(environment)
    val cluster     = settings.clusters.get("default")
    assertEquals((settings.installOnStart, settings.errors), (true, Nil))
    assertEquals(cluster.map(_.uris.size), Some(2))
    assertEquals(cluster.map(_.indexName("product")), Some("shop-product"))
    assertEquals(cluster.flatMap(_.auth.username), Some("shop"))
    assertEquals(CachesSettings.from(environment).caches.get("entity:product").flatMap(_.maxSize), Some(50000))
  }
}
