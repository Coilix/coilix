package dev.coilix.opentelemetry

import dev.coilix.metrics.MetricSelection
import io.opentelemetry.sdk.common.CompletableResultCode
import io.opentelemetry.sdk.metrics.InstrumentType
import io.opentelemetry.sdk.metrics.`export`.MetricExporter
import io.opentelemetry.sdk.metrics.data.AggregationTemporality
import io.opentelemetry.sdk.metrics.data.MetricData
import java.util.Collection as JavaCollection
import scala.jdk.CollectionConverters.*

/** Sends through `exporter` only the metrics that `selection` keeps. */
case class SelectedMetricExporter(exporter: MetricExporter, selection: MetricSelection) extends MetricExporter {

  override def `export`(metrics: JavaCollection[MetricData]): CompletableResultCode =
    exporter.`export`(metrics.asScala.filterNot(data => selection.isDisabled(data.getName)).asJavaCollection)

  override def getAggregationTemporality(instrumentType: InstrumentType): AggregationTemporality =
    exporter.getAggregationTemporality(instrumentType)

  override def flush(): CompletableResultCode =
    exporter.flush()

  override def shutdown(): CompletableResultCode =
    exporter.shutdown()
}
