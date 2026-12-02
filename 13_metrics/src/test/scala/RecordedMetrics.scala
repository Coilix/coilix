package dev.coilix.metrics

import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.metrics.data.MetricData
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader
import scala.jdk.CollectionConverters.*

case class RecordedMetrics(reader: InMemoryMetricReader, provider: SdkMeterProvider) {

  def metrics: Metrics = OpenTelemetryMetrics(provider.get(OpenTelemetryMetrics.meterName))

  def collected: Map[String, MetricData] = reader.collectAllMetrics().asScala.map(data => data.getName -> data).toMap

  def longSums(name: String, tag: String): Map[String, Long] =
    collected.get(name).toList.flatMap(_.getLongSumData.getPoints.asScala).map(point =>
      Option(point.getAttributes.get(AttributeKey.stringKey(tag))).getOrElse("") -> point.getValue
    ).toMap
}

object RecordedMetrics {

  def apply(): RecordedMetrics = {
    val reader = InMemoryMetricReader.create()
    RecordedMetrics(reader, SdkMeterProvider.builder().registerMetricReader(reader).build())
  }
}
