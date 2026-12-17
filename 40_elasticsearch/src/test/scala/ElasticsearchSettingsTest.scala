package dev.coilix.elasticsearch

import com.typesafe.config.ConfigFactory
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.config.valuetype.Secret
import dev.coilix.metrics.Metrics
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class ElasticsearchSettingsTest extends CatsEffectSuite {

  private def settingsOf(hocon: String): ElasticsearchSettings =
    ElasticsearchSettings.from(Environment.of(TypesafeConfigTree(ConfigFactory.parseString(hocon))))

  test("reads the clusters with their names in kebab case, leaving the rest at their defaults") {
    val settings  = settingsOf("""
      coilix.elasticsearch {
        install-on-start = true
        clusters {
          default { uris = ["http://es-1:9200", "http://es-2:9200"], prefix = shop, auth.api-key = k3y }
          telemetry {
            uris = ["https://telemetry:9200"]
            request-timeout = 5s
            concurrency.writes = 4
            connections.max-total = 40
            retry.max-attempts = 2
            modify-attempts = 5
          }
        }
      }""")
    val telemetry = settings.clusters("telemetry")
    assertEquals(settings.installOnStart, true)
    assertEquals(settings.clusters("default").uris, List("http://es-1:9200", "http://es-2:9200"))
    assertEquals(settings.clusters("default").auth.apiKey, Some(Secret("k3y")))
    assertEquals(settings.clusters("default").indexName("order"), "shop-order")
    assertEquals(
      (telemetry.requestTimeout, telemetry.concurrency, telemetry.connections.maxTotal, telemetry.retry.maxAttempts),
      (5.seconds, ElasticsearchConcurrencySettings(reads = 64, writes = 4), 40, 2)
    )
    assertEquals((telemetry.modifyAttempts, telemetry.prefix, telemetry.indexName("order")), (5, "", "order"))
  }

  test("has no clusters without the section") {
    assertEquals(settingsOf("app.name = demo"), ElasticsearchSettings())
  }

  test("refuses to open clusters whose pool of connections cannot hold their reads and writes") {
    val settings = settingsOf("""
      coilix.elasticsearch.clusters {
        default.uris = ["http://es:9200"]
        small { uris = ["http://es:9200"], connections.max-total = 10, concurrency { reads = 8, writes = 4 } }
      }""")
    assertEquals(settings.errors, List(ElasticsearchStartupError.TooFewConnections("small", 10, 12)))
    ElasticsearchMetrics(Metrics.noop).flatMap { metrics =>
      ElasticsearchClients.resource(settings, metrics).use_.attempt.map { result =>
        assert(result.left.exists(_.getMessage.contains("small")), result.toString)
      }
    }
  }
}
