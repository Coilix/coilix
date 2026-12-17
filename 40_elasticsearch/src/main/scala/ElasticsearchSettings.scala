package dev.coilix.elasticsearch

import dev.coilix.config.Environment

/**
 * The Elasticsearch clusters of the application under `coilix.elasticsearch`, by their names.
 *
 * ```yaml
 * coilix.elasticsearch:
 *   install-on-start: true
 *   clusters:
 *     default:
 *       uris: [ "http://es-1:9200", "http://es-2:9200" ]
 *       prefix: shop
 *       auth:
 *         api-key: ${ES_API_KEY}
 *     telemetry:
 *       uris: [ "https://telemetry.example.com:9200" ]
 *       concurrency:
 *         writes: 4
 * ```
 *
 * An entity type or a sequence names its cluster, by default [[dev.coilix.elasticsearch.ElasticsearchClients.Default]].
 *
 * @param clusters
 *   the settings of each cluster by its name
 * @param installOnStart
 *   whether the application creates missing indexes and adds missing fields when it starts, instead of only checking them;
 *   meant for development and tests, while production installs them with the installer
 */
case class ElasticsearchSettings(clusters: Map[String, ElasticsearchClusterSettings] = Map.empty, installOnStart: Boolean = false) {

  /** Why the clusters cannot be opened: a pool of connections smaller than the reads and writes run at the same time. */
  def errors: List[ElasticsearchStartupError] =
    clusters.toList.sortBy(_._1).collect {
      case (name, cluster) if cluster.connections.maxTotal < cluster.concurrency.total =>
        ElasticsearchStartupError.TooFewConnections(name, cluster.connections.maxTotal, cluster.concurrency.total)
    }
}

/** Reads the clusters from the configuration. */
object ElasticsearchSettings {

  /** The section of the settings. */
  val path: String = "coilix.elasticsearch"

  /** The clusters under `coilix.elasticsearch`, or none when the section is missing. */
  def from(environment: Environment): ElasticsearchSettings =
    environment.get[ElasticsearchSettings](path).getOrElse(ElasticsearchSettings())
}
