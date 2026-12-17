package dev.coilix.elasticsearch

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/**
 * The Elasticsearch module: repositories of entities on the clusters under `coilix.elasticsearch.clusters`. It is turned off
 * with `coilix.modules.elasticsearch.enabled = false`, and makes no beans while no cluster `default` is configured.
 */
@Registered
object ElasticsearchModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[ElasticsearchConfiguration])
}
