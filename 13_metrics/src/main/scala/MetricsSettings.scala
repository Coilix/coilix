package dev.coilix.metrics

import dev.coilix.config.Environment

/**
 * The settings of the metrics under `coilix.metrics`.
 *
 * ```hocon
 * coilix.metrics {
 *   disabled = ["coilix_kafka_producer_*", "coilix_cache_evictions_total"]
 *   drop-tags { "coilix_kafka_consumer_lag" = ["partition"] }
 * }
 * ```
 *
 * @param disabled
 *   the names, with `*`, of the metrics not to record
 * @param dropTags
 *   the tags to leave out, for the names, with `*`, of the metrics
 */
case class MetricsSettings(disabled: List[String] = Nil, dropTags: Map[String, List[String]] = Map.empty)

/** Reading the settings. */
object MetricsSettings {

  /** The section of the settings. */
  val path: String = "coilix.metrics"

  /** The settings in `environment`, with the defaults for missing keys. */
  def from(environment: Environment): MetricsSettings =
    environment.get[MetricsSettings](path).getOrElse(MetricsSettings())
}
