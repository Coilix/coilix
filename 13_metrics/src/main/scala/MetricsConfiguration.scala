package dev.coilix.metrics

import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.common.ResourceIO
import io.opentelemetry.api.OpenTelemetry

/**
 * The beans of the metrics module: `openTelemetry`, which records nothing unless another module or the application provides
 * an OpenTelemetry with an SDK, `metrics` on its meter, and `unrecognizedValueCounter`.
 */
@Configuration
final class MetricsConfiguration {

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

  /** Counts the values of open enums that no case knows, while the context is open. */
  @Bean
  def unrecognizedValueCounter(openTelemetry: OpenTelemetry): ResourceIO[UnrecognizedValueCounter] =
    UnrecognizedValueCounter.listening(openTelemetry.getMeter(OpenTelemetryMetrics.meterName))
}
