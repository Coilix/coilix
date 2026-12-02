package dev.coilix.opentelemetry

import io.opentelemetry.sdk.common.CompletableResultCode
import io.opentelemetry.sdk.metrics.InstrumentType
import io.opentelemetry.sdk.metrics.`export`.CollectionRegistration
import io.opentelemetry.sdk.metrics.`export`.MetricReader
import io.opentelemetry.sdk.metrics.data.AggregationTemporality
import io.opentelemetry.sdk.metrics.data.MetricData
import java.util.concurrent.atomic.AtomicReference
import scala.jdk.CollectionConverters.*

/**
 * A reader of the OpenTelemetry SDK that collects the metrics when asked, for an exposition that a monitoring system scrapes.
 * Sums are cumulative, as Prometheus expects.
 *
 * The SDK registers the reader through a Java callback outside `IO`, so the registration is kept in an `AtomicReference`.
 */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
case class CollectingMetricReader(registration: AtomicReference[Option[CollectionRegistration]]) extends MetricReader {

  /** The current values of all metrics, none before the SDK registered the reader. */
  def collect: List[MetricData] =
    registration.get.toList.flatMap(_.collectAllMetrics().asScala)

  override def register(registered: CollectionRegistration): Unit =
    registration.set(Some(registered))

  override def getAggregationTemporality(instrumentType: InstrumentType): AggregationTemporality =
    AggregationTemporality.CUMULATIVE

  override def forceFlush(): CompletableResultCode =
    CompletableResultCode.ofSuccess()

  override def shutdown(): CompletableResultCode = {
    registration.set(None)
    CompletableResultCode.ofSuccess()
  }
}

/** Creates the reader. */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
object CollectingMetricReader {

  /** A reader that the SDK has not registered yet. */
  def apply(): CollectingMetricReader =
    CollectingMetricReader(AtomicReference(None))
}
