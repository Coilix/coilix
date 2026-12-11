package dev.coilix.opentelemetry

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnProperty
import dev.coilix.annotation.Configuration
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment
import dev.coilix.metrics.MetricSelection
import dev.coilix.metrics.MetricsExposition
import io.opentelemetry.api.OpenTelemetry
import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.exporter.otlp.http.metrics.OtlpHttpMetricExporter
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.metrics.InstrumentSelector
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.metrics.SdkMeterProviderBuilder
import io.opentelemetry.sdk.metrics.View
import io.opentelemetry.sdk.metrics.`export`.MetricReader
import io.opentelemetry.sdk.metrics.`export`.PeriodicMetricReader
import io.opentelemetry.sdk.resources.Resource as SdkResource
import java.time.Duration

/**
 * The beans of the OpenTelemetry module: `openTelemetrySettings` from `coilix.opentelemetry`, the SDK as the bean
 * `openTelemetry`, which replaces the one without an SDK of the metrics module, and, unless
 * `coilix.opentelemetry.prometheus = false`, the reader `collectingMetricReader` with the exposition `metricsExposition` for
 * `GET /metrics`. With `coilix.opentelemetry.otlp.endpoint` the SDK also sends the metrics over OTLP.
 */
@Configuration
final class OpenTelemetryConfiguration {

  /** The settings of OpenTelemetry. */
  @Bean
  def openTelemetrySettings(environment: Option[Environment]): OpenTelemetrySettings =
    environment.fold(OpenTelemetrySettings())(OpenTelemetrySettings.from)

  /** The reader that collects the metrics for `GET /metrics`. */
  @Bean
  @ConditionalOnProperty(name = "coilix.opentelemetry.prometheus", matchIfMissing = true)
  def collectingMetricReader(selection: Option[MetricSelection]): CollectingMetricReader =
    CollectingMetricReader(selection.getOrElse(MetricSelection.all))

  /** The metrics in the Prometheus text format. */
  @Bean
  @ConditionalOnProperty(name = "coilix.opentelemetry.prometheus", matchIfMissing = true)
  def metricsExposition(reader: CollectingMetricReader): MetricsExposition =
    PrometheusExposition(reader)

  /** The SDK with the readers of the settings, closed with the context, which sends the last metrics over OTLP. */
  @Bean
  def openTelemetry(
    settings:  OpenTelemetrySettings,
    reader:    Option[CollectingMetricReader],
    selection: Option[MetricSelection]
  ): ResourceIO[OpenTelemetry] =
    Resource.make(IO(OpenTelemetryConfiguration.sdk(settings, reader, selection.getOrElse(MetricSelection.all))))(sdk =>
      IO.blocking(sdk.close())
    ).map(sdk => sdk)
}

/** Builds the SDK. */
object OpenTelemetryConfiguration {

  /**
   * The SDK with a meter provider that `reader` and, with an endpoint, an OTLP exporter read, leaving out what `selection`
   * leaves out.
   */
  def sdk(settings: OpenTelemetrySettings, reader: Option[CollectingMetricReader], selection: MetricSelection): OpenTelemetrySdk =
    OpenTelemetrySdk
      .builder()
      .setMeterProvider(meterProvider(settings, reader.toList ++ otlpReader(settings.otlp, selection), selection))
      .build()

  private def meterProvider(
    settings:  OpenTelemetrySettings,
    readers:   List[MetricReader],
    selection: MetricSelection
  ): SdkMeterProvider =
    readers
      .foldLeft(viewed(SdkMeterProvider.builder().setResource(resourceOf(settings)), selection))(
        (builder: SdkMeterProviderBuilder, reader) =>
          builder.registerMetricReader(reader)
      )
      .build()

  /**
   * The views of `selection`: a metric with dropped tags gets a filter of its attributes. The readers leave out disabled
   * metrics instead, because a view that drops a metric would not stop another view that matches it.
   */
  def viewed(builder: SdkMeterProviderBuilder, selection: MetricSelection): SdkMeterProviderBuilder =
    selection.droppedTags.toList.foldLeft(builder)((current, entry) =>
      current.registerView(selector(entry._1), View.builder().setAttributeFilter((key: String) => !entry._2.contains(key)).build())
    )

  private def selector(pattern: String): InstrumentSelector =
    InstrumentSelector.builder().setName(pattern).build()

  private def resourceOf(settings: OpenTelemetrySettings): SdkResource =
    settings.serviceName.fold(SdkResource.getDefault)(name =>
      SdkResource.getDefault.merge(SdkResource.create(Attributes.of(AttributeKey.stringKey("service.name"), name)))
    )

  private def otlpReader(otlp: OtlpSettings, selection: MetricSelection): Option[MetricReader] =
    otlp.endpoint.map { endpoint =>
      val exporter = otlp.headers
        .foldLeft(OtlpHttpMetricExporter.builder().setEndpoint(endpoint))((builder, header) =>
          builder.addHeader(header._1, header._2.value)
        )
        .build()
      PeriodicMetricReader.builder(SelectedMetricExporter(
        exporter,
        selection
      )).setInterval(Duration.ofNanos(otlp.interval.toNanos)).build()
    }
}
