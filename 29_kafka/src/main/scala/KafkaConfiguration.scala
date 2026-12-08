package dev.coilix.kafka

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment
import dev.coilix.metrics.OpenTelemetryMetrics
import io.opentelemetry.api.OpenTelemetry

/**
 * The beans of the `kafka` module: `kafkaSettings`, `kafkaClients`, with a client for each entry of
 * `coilix.kafka.clients`, `kafkaMetricsRegistry` with the metrics of the open clients and `kafkaMetrics`, which observes
 * chosen ones.
 */
@Configuration
final class KafkaConfiguration {

  /** The settings under `coilix.kafka`, or no clients in a context without an environment. */
  @Bean
  def kafkaSettings(environment: Option[Environment]): KafkaSettings =
    environment.fold(KafkaSettings())(KafkaSettings.from)

  /** The Kafka clients, whose producers, consumers and admin clients close with the context. */
  @Bean
  def kafkaClients(settings: KafkaSettings, metrics: KafkaMetricsRegistry): ResourceIO[KafkaClients] =
    KafkaClients.resource(settings, Some(metrics))

  /** The metrics of the open Kafka clients, which their reporters keep. */
  @Bean
  def kafkaMetricsRegistry: ResourceIO[KafkaMetricsRegistry] = KafkaMetricsRegistry.resource

  /** Observes chosen metrics of the Kafka clients while the context is open, none without the metrics module. */
  @Bean
  def kafkaMetrics(openTelemetry: Option[OpenTelemetry], registry: KafkaMetricsRegistry): ResourceIO[KafkaMetrics] =
    openTelemetry.fold(Resource.pure[IO, KafkaMetrics](KafkaMetrics(Nil)))(telemetry =>
      KafkaMetrics.observing(telemetry.getMeter(OpenTelemetryMetrics.meterName), registry)
    )
}
