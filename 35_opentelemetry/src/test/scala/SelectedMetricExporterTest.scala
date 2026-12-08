package dev.coilix.opentelemetry

import cats.effect.IO
import dev.coilix.metrics.MetricSelection
import dev.coilix.metrics.OpenTelemetryMetrics
import io.opentelemetry.sdk.common.CompletableResultCode
import io.opentelemetry.sdk.metrics.InstrumentType
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.metrics.`export`.MetricExporter
import io.opentelemetry.sdk.metrics.`export`.PeriodicMetricReader
import io.opentelemetry.sdk.metrics.data.AggregationTemporality
import io.opentelemetry.sdk.metrics.data.MetricData
import java.util.Collection as JavaCollection
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import munit.CatsEffectSuite
import scala.jdk.CollectionConverters.*

class SelectedMetricExporterTest extends CatsEffectSuite {

  private case class Capturing(names: AtomicReference[Set[String]]) extends MetricExporter {

    override def `export`(metrics: JavaCollection[MetricData]): CompletableResultCode = {
      val _ = names.updateAndGet(_ ++ metrics.asScala.map(_.getName))
      CompletableResultCode.ofSuccess()
    }

    override def getAggregationTemporality(instrumentType: InstrumentType): AggregationTemporality =
      AggregationTemporality.CUMULATIVE

    override def flush(): CompletableResultCode = CompletableResultCode.ofSuccess()

    override def shutdown(): CompletableResultCode = CompletableResultCode.ofSuccess()
  }

  test("sends only the metrics that the selection keeps") {
    val capturing = Capturing(AtomicReference(Set.empty))
    val exporter  = SelectedMetricExporter(capturing, MetricSelection(List("shop_carts_*"), Map.empty))
    val provider  = SdkMeterProvider.builder().registerMetricReader(PeriodicMetricReader.create(exporter)).build()
    val metrics   = OpenTelemetryMetrics(provider.get(OpenTelemetryMetrics.meterName))
    (metrics.counter("shop_orders_total").increment() *> metrics.gauge("shop_carts_open").set(2))
      .flatMap(_ => IO.blocking(provider.forceFlush().join(10, TimeUnit.SECONDS)))
      .guarantee(IO.blocking(provider.close()))
      .map(_ => assertEquals(capturing.names.get.filter(_.startsWith("shop_")), Set("shop_orders_total")))
  }
}
