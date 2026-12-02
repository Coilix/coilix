package dev.coilix.metrics

import cats.effect.IO
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

class OpenTelemetryMetricsTest extends CatsEffectSuite {

  test("counts per series of tags") {
    val recorded = RecordedMetrics()
    val orders   = recorded.metrics.counter("shop_orders_total", "Orders")
    (orders.increment("channel" -> "web") *> orders.add(2, "channel" -> "web") *> orders.increment("channel" -> "phone"))
      .map(_ => assertEquals(recorded.longSums("shop_orders_total", "channel"), Map("web" -> 3L, "phone" -> 1L)))
  }

  test("keeps the last value of a gauge and records durations of effects in a histogram") {
    val recorded = RecordedMetrics()
    val open     = recorded.metrics.gauge("shop_open_carts")
    val duration = recorded.metrics.histogram("shop_checkout_seconds", unit = "s")
    for {
      _      <- open.set(4) *> open.set(2)
      result <- duration.timed(IO.sleep(10.millis).as("paid")) *> duration.recordDuration(2.seconds)
    } yield {
      val data      = recorded.collected
      assertEquals(data("shop_open_carts").getDoubleGaugeData.getPoints.asScala.map(_.getValue).toList, List(2.0))
      val histogram = data("shop_checkout_seconds").getHistogramData.getPoints.asScala.toList
      assertEquals(histogram.map(_.getCount), List(2L))
      assert(histogram.forall(_.getSum >= 2.01), histogram.toString)
      assertEquals(result, ())
    }
  }
}
