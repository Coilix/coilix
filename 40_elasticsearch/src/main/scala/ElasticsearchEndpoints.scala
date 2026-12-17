package dev.coilix.elasticsearch

import dev.coilix.cluster.ClusterEndpoint

/** What the replicas of an application tell each other about the documents and numbers they keep in memory. */
object ElasticsearchEndpoints {

  /** Removes written documents from the caches of entities. */
  val Evict: ClusterEndpoint[EvictDocuments, Unit] = ClusterEndpoint("elasticsearch.evict-documents")

  /** Drops the numbers taken in advance from a counter that was reset. */
  val Discard: ClusterEndpoint[DiscardNumbers, Unit] = ClusterEndpoint("elasticsearch.discard-numbers")
}
