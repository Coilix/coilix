package dev.coilix.elasticsearch

import dev.coilix.common.CoilixException

/** Thrown when code asks for a cluster that `coilix.elasticsearch.clusters` does not configure. */
final class NoSuchElasticsearchClusterException(val name: String, val configured: List[String])
    extends CoilixException(NoSuchElasticsearchClusterException.message(name, configured))

/** The message of the exception. */
object NoSuchElasticsearchClusterException {

  private def message(name: String, configured: List[String]): String =
    if (configured.isEmpty) {
      s"No Elasticsearch cluster named $name: coilix.elasticsearch.clusters configures none"
    } else {
      s"No Elasticsearch cluster named $name under coilix.elasticsearch.clusters; configured: ${configured.mkString(", ")}"
    }
}
