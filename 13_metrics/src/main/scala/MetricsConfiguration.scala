package dev.coilix.metrics

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.cache.CacheRegistry
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment
import io.opentelemetry.api.OpenTelemetry

/**
 * The beans of the metrics module: `openTelemetry`, which records nothing unless another module or the application provides
 * an OpenTelemetry with an SDK, `metrics` on its meter, `metricSelection` with the metrics and tags left out by
 * `coilix.metrics` and the `MetricFilter` beans, `cacheMetrics` with the statistics of the open caches, and
 * `unrecognizedValueCounter`.
 */
@Configuration
final class MetricsConfiguration {

  /** The settings of the metrics. */
  @Bean
  def metricsSettings(environment: Option[Environment]): MetricsSettings =
    environment.fold(MetricsSettings())(MetricsSettings.from)

  /** The metrics and tags left out by the settings and the filters of the application. */
  @Bean
  def metricSelection(settings: MetricsSettings, filters: List[MetricFilter]): MetricSelection =
    MetricSelection.of(settings, filters)

  /** OpenTelemetry without an SDK, used when no other bean provides one. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[OpenTelemetry]))
  def openTelemetry: OpenTelemetry =
    OpenTelemetry.noop()

  /** The instruments of the application and of Coilix on the meter `dev.coilix`. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[Metrics]))
  def metrics(openTelemetry: OpenTelemetry): Metrics =
    OpenTelemetryMetrics(openTelemetry.getMeter(OpenTelemetryMetrics.meterName))

  /** Observes the statistics of the open caches while the context is open, none when the cache module is off. */
  @Bean
  def cacheMetrics(openTelemetry: OpenTelemetry, registry: Option[CacheRegistry]): ResourceIO[CacheMetrics] =
    registry.fold(Resource.pure[IO, CacheMetrics](CacheMetrics(Nil)))(
      CacheMetrics.observing(openTelemetry.getMeter(OpenTelemetryMetrics.meterName), _)
    )

  /** Counts the values of open enums that no case knows, while the context is open. */
  @Bean
  def unrecognizedValueCounter(openTelemetry: OpenTelemetry): ResourceIO[UnrecognizedValueCounter] =
    UnrecognizedValueCounter.listening(openTelemetry.getMeter(OpenTelemetryMetrics.meterName))
}
