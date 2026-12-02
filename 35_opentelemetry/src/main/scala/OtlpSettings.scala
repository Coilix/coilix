package dev.coilix.opentelemetry

import dev.coilix.config.valuetype.Secret
import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * Sending the metrics over OTLP with HTTP, under `coilix.opentelemetry.otlp`.
 *
 * @param endpoint
 *   where the metrics go, such as `http://collector:4318/v1/metrics`; nothing is sent when not set
 * @param interval
 *   how often the metrics are sent
 * @param headers
 *   the headers of the requests, such as an API key of the receiver, hidden in logs
 */
case class OtlpSettings(
  endpoint: Option[String]      = None,
  interval: FiniteDuration      = 60.seconds,
  headers:  Map[String, Secret] = Map.empty
)
