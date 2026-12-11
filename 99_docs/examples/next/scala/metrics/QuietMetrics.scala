package com.example
package metrics

import dev.coilix.annotation.Component
import dev.coilix.metrics.MetricFilter

@Component
final class QuietMetrics extends MetricFilter {
  override def disabled: List[String] = List("coilix_processing_*")

  override def droppedTags: Map[String, Set[String]] = Map("http_server_request_duration_seconds" -> Set("status"))
}
