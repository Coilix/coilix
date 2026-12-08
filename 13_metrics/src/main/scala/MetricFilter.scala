package dev.coilix.metrics

/**
 * Leaves out metrics or tags that an application does not need, in code, next to `coilix.metrics.disabled` and
 * `coilix.metrics.drop-tags`; every `MetricFilter` bean adds to the configuration.
 *
 * ```scala
 * @Component
 * final class QuietMetrics extends MetricFilter {
 *   override def disabled: List[String] = List("coilix_kafka_producer_*")
 *   override def droppedTags: Map[String, Set[String]] = Map("coilix_kafka_consumer_lag" -> Set("partition"))
 * }
 * ```
 *
 * A name may hold `*`, which matches any text. A metric whose name matches a pattern of `disabled` is not recorded; a metric
 * matching a pattern of `droppedTags` is recorded without those tags, its series summed over their values. A metric should
 * match at most one pattern of `droppedTags`. Without an OpenTelemetry SDK nothing is recorded anyway.
 */
trait MetricFilter {

  /** The names, with `*`, of the metrics not to record. */
  def disabled: List[String] = Nil

  /** The tags to leave out, for the names, with `*`, of the metrics. */
  def droppedTags: Map[String, Set[String]] = Map.empty
}
