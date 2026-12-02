package dev.coilix.opentelemetry

import dev.coilix.config.Environment

/**
 * The settings of OpenTelemetry under `coilix.opentelemetry`.
 *
 * @param serviceName
 *   the `service.name` of the metrics, which an OTLP receiver shows; the default of the SDK when not set
 * @param prometheus
 *   whether the metrics are collected for `GET /metrics` of the management server
 * @param otlp
 *   sending the metrics over OTLP
 */
case class OpenTelemetrySettings(
  serviceName: Option[String] = None,
  prometheus:  Boolean        = true,
  otlp:        OtlpSettings   = OtlpSettings()
)

/** Reading the settings. */
object OpenTelemetrySettings {

  /** The section of the settings. */
  val path: String = "coilix.opentelemetry"

  /** The settings in `environment`, with the defaults for missing keys. */
  def from(environment: Environment): OpenTelemetrySettings =
    environment.get[OpenTelemetrySettings](path).getOrElse(OpenTelemetrySettings())
}
