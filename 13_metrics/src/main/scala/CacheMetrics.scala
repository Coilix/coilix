package dev.coilix.metrics

import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.cache.CacheRegistry
import dev.coilix.cache.CacheSnapshot
import dev.coilix.common.ResourceIO
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.metrics.Meter
import io.opentelemetry.api.metrics.ObservableLongMeasurement
import java.util.function.Consumer

/**
 * The statistics of the open caches of a [[dev.coilix.cache.CacheRegistry]], read when the metrics are collected:
 *
 *   - `coilix_cache_requests_total` with `result` `hit` or `miss`,
 *   - `coilix_cache_loads_total` with `result` `success` or `failure`,
 *   - `coilix_cache_evictions_total`, values removed for their size or expiry,
 *   - `coilix_cache_size`, the estimated number of values kept,
 *
 * each tagged with `cache`, the name of the cache. Caches whose settings do not record statistics report only their size.
 *
 * @param instruments
 *   the observed instruments, closed with the resource
 */
case class CacheMetrics(instruments: List[AutoCloseable])

/** Observes the caches. */
object CacheMetrics {

  /** The name of the counter of reads. */
  val requests: String = "coilix_cache_requests_total"

  /** The name of the counter of loads. */
  val loads: String = "coilix_cache_loads_total"

  /** The name of the counter of evictions. */
  val evictions: String = "coilix_cache_evictions_total"

  /** The name of the gauge of sizes. */
  val size: String = "coilix_cache_size"

  /** Metrics on `meter` of the caches in `registry`, observed while the resource is open. */
  def observing(meter: Meter, registry: CacheRegistry): ResourceIO[CacheMetrics] =
    List(
      instrument(
        IO(meter.counterBuilder(requests).setDescription("Reads of the caches, hits and misses").buildWithCallback(observed(
          registry,
          recordRequests
        )))
      ),
      instrument(
        IO(meter.counterBuilder(loads).setDescription("Loads of values into the caches").buildWithCallback(observed(
          registry,
          recordLoads
        )))
      ),
      instrument(
        IO(
          meter
            .counterBuilder(evictions)
            .setDescription("Values removed from the caches for their size or expiry")
            .buildWithCallback(observed(registry, recordEvictions))
        )
      ),
      instrument(
        IO(
          meter
            .gaugeBuilder(size)
            .setDescription("The estimated number of values kept in the caches")
            .ofLongs()
            .buildWithCallback(measurement => registry.current.foreach(cache => measurement.record(cache.size, tagged(cache))))
        )
      )
    ).sequence.map(CacheMetrics(_))

  private def instrument(created: IO[AutoCloseable]): ResourceIO[AutoCloseable] =
    Resource.make(created)(instrument => IO(instrument.close()))

  private def observed(
    registry: CacheRegistry,
    record:   (ObservableLongMeasurement, CacheSnapshot) => Unit
  ): Consumer[ObservableLongMeasurement] =
    measurement => registry.current.filter(_.recordsStatistics).foreach(record(measurement, _))

  private def recordRequests(measurement: ObservableLongMeasurement, cache: CacheSnapshot): Unit = {
    measurement.record(cache.statistics.hits, tagged(cache, "result" -> "hit"))
    measurement.record(cache.statistics.misses, tagged(cache, "result" -> "miss"))
  }

  private def recordLoads(measurement: ObservableLongMeasurement, cache: CacheSnapshot): Unit = {
    measurement.record(cache.statistics.loadSuccesses, tagged(cache, "result" -> "success"))
    measurement.record(cache.statistics.loadFailures, tagged(cache, "result" -> "failure"))
  }

  private def recordEvictions(measurement: ObservableLongMeasurement, cache: CacheSnapshot): Unit =
    measurement.record(cache.statistics.evictions, tagged(cache))

  private def tagged(cache: CacheSnapshot, tags: (String, String)*): Attributes =
    OpenTelemetryMetrics.attributes(("cache" -> cache.name) +: tags)
}
