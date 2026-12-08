package dev.coilix.opentelemetry

import dev.coilix.metrics.MetricSelection
import dev.coilix.metrics.OpenTelemetryMetrics
import munit.CatsEffectSuite

class PrometheusTextTest extends CatsEffectSuite {

  private def collected(
    record:    OpenTelemetryMetrics => cats.effect.IO[Unit],
    selection: MetricSelection = MetricSelection.all
  ): cats.effect.IO[String] = {
    val reader = CollectingMetricReader(selection)
    val sdk    = OpenTelemetryConfiguration.sdk(OpenTelemetrySettings(), Some(reader), selection)
    record(OpenTelemetryMetrics(sdk.getMeter(OpenTelemetryMetrics.meterName))) *>
      PrometheusExposition(reader).render
        .guarantee(cats.effect.IO.blocking(sdk.close()))
  }

  test("writes counters with their help, type and series of tags") {
    collected { metrics =>
      val orders = metrics.counter("shop_orders_total", "Orders \"placed\"")
      orders.increment("channel" -> "web") *> orders.add(2, "channel" -> "phone\nline")
    }.map { text =>
      assert(text.contains("# HELP shop_orders_total Orders \"placed\"\n"), text)
      assert(text.contains("# TYPE shop_orders_total counter\n"), text)
      assert(text.contains("shop_orders_total{channel=\"web\"} 1\n"), text)
      assert(text.contains("shop_orders_total{channel=\"phone\\nline\"} 2\n"), text)
    }
  }

  test("leaves out the disabled metrics and the dropped tags, summing the series over them") {
    val selection =
      MetricSelection(List("shop_carts_*", "shop_refunds_total"), Map("shop_*" -> Set("channel"), "shop_refunds_total" -> Set("x")))
    collected(
      metrics => {
        val orders = metrics.counter("shop_orders_total")
        orders.increment("channel" -> "web", "country" -> "pl") *> orders.add(2, "channel" -> "phone", "country" -> "pl") *>
          metrics.gauge("shop_carts_open").set(3) *> metrics.counter("shop_refunds_total").increment()
      },
      selection
    ).map { text =>
      assert(text.contains("shop_orders_total{country=\"pl\"} 3\n"), text)
      assert(!text.contains("shop_carts_open"), text)
      assert(!text.contains("shop_refunds_total"), text)
    }
  }

  test("writes gauges and histograms with cumulative buckets, a sum and a count") {
    collected { metrics =>
      val carts    = metrics.gauge("shop.open-carts")
      val duration = metrics.histogram("shop_checkout_seconds")
      carts.set(3) *> duration.record(0.002) *> duration.record(7)
    }.map { text =>
      assert(text.contains("# TYPE shop_open_carts gauge\nshop_open_carts 3.0\n"), text)
      assert(text.contains("# TYPE shop_checkout_seconds histogram\n"), text)
      assert(text.contains("shop_checkout_seconds_bucket{le=\"5.0\"} 1\n"), text)
      assert(text.contains("shop_checkout_seconds_bucket{le=\"10.0\"} 2\n"), text)
      assert(text.contains("shop_checkout_seconds_bucket{le=\"+Inf\"} 2\n"), text)
      assert(text.contains("shop_checkout_seconds_sum 7.002\n"), text)
      assert(text.contains("shop_checkout_seconds_count 2\n"), text)
    }
  }
}
