package dev.coilix.elasticsearch

import cats.effect.IO
import dev.coilix.cluster.ClusterEndpoint
import dev.coilix.cluster.ClusterHandler
import dev.coilix.cluster.Member

/** Removes the documents that another replica wrote from the caches of this one. */
case class EvictDocumentsHandler(caches: EntityCaches) extends ClusterHandler[EvictDocuments, Unit] {

  override def endpoint: ClusterEndpoint[EvictDocuments, Unit] = ElasticsearchEndpoints.Evict

  override def handle(request: EvictDocuments, from: Member): IO[Unit] = caches.evictHere(request.entity, request.ids)
}
