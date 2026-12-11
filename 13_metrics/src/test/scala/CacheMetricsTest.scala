package dev.coilix.metrics

import cats.effect.IO
import dev.coilix.cache.CacheRegistry
import dev.coilix.cache.CacheSettings
import dev.coilix.cache.Caches
import dev.coilix.cache.CachesSettings
import io.opentelemetry.api.common.AttributeKey
import munit.CatsEffectSuite
import scala.jdk.CollectionConverters.*

final class CacheMetricsTest extends CatsEffectSuite {

  private val settings = CachesSettings(Map("quiet" -> CacheSettings(recordStatistics = false)))

  test("reports the reads, loads, evictions and size of each open cache") {
    val recorded = RecordedMetrics()
    val registry = CacheRegistry()
    val caches   = Caches.default(settings, registry)
    val opened   = for {
      _     <- CacheMetrics.observing(recorded.provider.get(OpenTelemetryMetrics.meterName), registry)
      parts <- caches.resource[String, Int]("parts")
      quiet <- caches.resource[String, Int]("quiet")
    } yield (parts, quiet)
    opened.use { (parts, quiet) =>
      for {
        _ <- parts.getOrLoad("brake")(IO.pure(1)) *> parts.get("brake") *> parts.get("wheel")
        _ <- parts.getOrLoad("lamp")(IO.raiseError(RuntimeException("no lamp"))).attempt
        _ <- quiet.put("lamp", 3) *> quiet.get("lamp")
      } yield {
        assertEquals(recorded.longSums(CacheMetrics.requests, "result"), Map("hit" -> 1L, "miss" -> 3L))
        assertEquals(recorded.longSums(CacheMetrics.loads, "result"), Map("success" -> 1L, "failure" -> 1L))
        assertEquals(recorded.longSums(CacheMetrics.evictions, "cache"), Map("parts" -> 0L))
        assertEquals(sizes(recorded), Map("parts" -> 1L, "quiet" -> 1L))
      }
    }
  }

  test("stops observing the caches when the resource is closed") {
    val recorded = RecordedMetrics()
    val registry = CacheRegistry()
    val observed = CacheMetrics.observing(recorded.provider.get(OpenTelemetryMetrics.meterName), registry)
    observed.flatMap(_ => Caches.default(settings, registry).resource[String, Int]("parts")).use_ *>
      IO(assertEquals(recorded.collected.keySet.filter(_.startsWith("coilix_cache")), Set.empty[String]))
  }

  private def sizes(recorded: RecordedMetrics): Map[String, Long] =
    recorded.collected
      .get(CacheMetrics.size)
      .toList
      .flatMap(_.getLongGaugeData.getPoints.asScala)
      .map(point => point.getAttributes.get(AttributeKey.stringKey("cache")) -> point.getValue.longValue)
      .toMap
}
