package dev.coilix.demo
package workshop

import dev.coilix.annotation.Component
import dev.coilix.kafka.KafkaMetrics
import dev.coilix.metrics.MetricFilter

/**
 * The workshop watches the lag of the check-in topic as a whole, so the lag is reported without its partition; the evictions
 * of the caches are left out in `coilix.metrics.disabled`.
 */
@Component
final class WorkshopMetricFilter extends MetricFilter {

  override def droppedTags: Map[String, Set[String]] = Map(KafkaMetrics.lag -> Set("partition"))
}
