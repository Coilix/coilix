package dev.coilix.metrics

import com.typesafe.config.ConfigFactory
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import munit.FunSuite

final class MetricSelectionTest extends FunSuite {

  test("reads the disabled metrics and the dropped tags from coilix.metrics") {
    val config = """coilix.metrics {
                   |  disabled = ["coilix_kafka_producer_*", "coilix_cache_evictions_total"]
                   |  drop-tags { "coilix_kafka_consumer_lag" = ["partition"] }
                   |}""".stripMargin
    assertEquals(
      MetricsSettings.from(Environment.of(TypesafeConfigTree(ConfigFactory.parseString(config)))),
      MetricsSettings(
        List("coilix_kafka_producer_*", "coilix_cache_evictions_total"),
        Map("coilix_kafka_consumer_lag" -> List("partition"))
      )
    )
  }

  test("joins the settings and the filters of the application") {
    val filter    = new MetricFilter {
      override def disabled:    List[String]             = List("shop_*", "coilix_cache_size")
      override def droppedTags: Map[String, Set[String]] = Map("coilix_kafka_consumer_lag" -> Set("topic"))
    }
    val settings  = MetricsSettings(List("coilix_cache_size"), Map("coilix_kafka_consumer_lag" -> List("partition")))
    val selection = MetricSelection.of(settings, List(filter))
    assertEquals(selection.disabled, List("coilix_cache_size", "shop_*"))
    assertEquals(selection.droppedTagsOf("coilix_kafka_consumer_lag"), Set("partition", "topic"))
    assertEquals((selection.isDisabled("shop_orders_total"), selection.isDisabled("shopping_total")), (true, false))
  }

  test("matches * against any text and the rest of the pattern literally") {
    assertEquals(
      List("coilix_*_total", "coilix_cache_size", "a.b*").map(pattern =>
        List("coilix_cache_loads_total", "coilix_cache_size", "a.bc", "axbc").filter(MetricSelection.matches(pattern, _))
      ),
      List(List("coilix_cache_loads_total"), List("coilix_cache_size"), List("a.bc"))
    )
  }
}
