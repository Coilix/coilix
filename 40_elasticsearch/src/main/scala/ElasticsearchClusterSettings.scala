package dev.coilix.elasticsearch

import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * The settings of one Elasticsearch cluster under `coilix.elasticsearch.clusters.<name>`.
 *
 * @param uris
 *   the nodes, such as `http://es-1:9200`, asked in turn; `https` uses the trust store of the JVM
 * @param prefix
 *   the beginning of the names of the indexes of the application, so that applications share a cluster
 * @param auth
 *   the credentials
 * @param refresh
 *   when a write becomes visible to searches
 * @param requestTimeout
 *   the longest wait for a response
 * @param concurrency
 *   how many reads and writes are sent at the same time
 * @param connections
 *   the pool of connections, which must hold the reads and writes sent at the same time
 * @param bulk
 *   the batches of bulk writes
 * @param retry
 *   how requests rejected by a busy cluster are sent again
 * @param modifyAttempts
 *   how many times a change of a document is read and written again when someone else changed it in between
 * @param stream
 *   how streams of documents read
 */
case class ElasticsearchClusterSettings(
  uris:           List[String],
  prefix:         String                           = "",
  auth:           ElasticsearchAuthSettings        = ElasticsearchAuthSettings(),
  refresh:        RefreshPolicy                    = RefreshPolicy.None,
  requestTimeout: FiniteDuration                   = 30.seconds,
  concurrency:    ElasticsearchConcurrencySettings = ElasticsearchConcurrencySettings(),
  connections:    ElasticsearchConnectionSettings  = ElasticsearchConnectionSettings(),
  bulk:           ElasticsearchBulkSettings        = ElasticsearchBulkSettings(),
  retry:          ElasticsearchRetrySettings       = ElasticsearchRetrySettings(),
  modifyAttempts: Int                              = 3,
  stream:         ElasticsearchStreamSettings      = ElasticsearchStreamSettings()
) {

  /** The name of an index of the application: the prefix, when there is one, and `name`, separated by `-`. */
  def indexName(name: String): String =
    if (prefix.isEmpty) name else s"$prefix-$name"
}
