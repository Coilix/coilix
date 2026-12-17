package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnProperty
import dev.coilix.annotation.Configuration
import dev.coilix.annotation.Primary
import dev.coilix.cache.CacheRegistry
import dev.coilix.cache.CachesSettings
import dev.coilix.cluster.Cluster
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment
import dev.coilix.entity.AccessHierarchy
import dev.coilix.entity.Entities
import dev.coilix.entity.EntityActor
import dev.coilix.entity.EntityChangeListener
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.SystemSequences
import dev.coilix.metrics.Metrics

/**
 * The beans of the Elasticsearch module, made only when `coilix.elasticsearch.clusters.default` is configured:
 *
 *   - `elasticsearchClients` with a client of each cluster, and `elasticsearchClient`, the client of the cluster `default`,
 *     marked as primary so that code takes it without choosing among clusters;
 *   - `entityIndexes`, which installs or checks the indexes of the registered entity types and sequences while the
 *     application starts;
 *   - `entityCaches`, the caches of the entity types that ask for one, cleared by the writes of every replica;
 *   - `entityRepository`, the repositories of all entity types, with the beans of the application of type
 *     [[dev.coilix.entity.AccessHierarchy]], [[dev.coilix.entity.EntityActor]] and
 *     [[dev.coilix.entity.EntityChangeListener]] when it has them;
 *   - `sequences`, the numbers of sequences, taken as [[dev.coilix.entity.Sequences]], or as
 *     [[dev.coilix.entity.SystemSequences]] by administration.
 */
@Configuration
@ConditionalOnProperty(name = "coilix.elasticsearch.clusters.default")
final class ElasticsearchConfiguration {

  /** The settings under `coilix.elasticsearch`. */
  @Bean
  def elasticsearchSettings(environment: Option[Environment]): ElasticsearchSettings =
    environment.fold(ElasticsearchSettings())(ElasticsearchSettings.from)

  /** The metrics of the clusters, recording nothing without a `metrics` bean. */
  @Bean
  def elasticsearchMetrics(metrics: Option[Metrics]): ResourceIO[ElasticsearchMetrics] =
    Resource.eval(metrics.fold(ElasticsearchMetrics.none)(ElasticsearchMetrics(_)))

  /** A client of each configured cluster. */
  @Bean
  def elasticsearchClients(settings: ElasticsearchSettings, metrics: ElasticsearchMetrics): ResourceIO[ElasticsearchClients] =
    ElasticsearchClients.resource(settings, metrics)

  /** The client of the cluster `default`. */
  @Bean
  @Primary
  def elasticsearchClient(clients: ElasticsearchClients): ElasticsearchClient =
    clients.client(ElasticsearchClients.Default)

  /** The indexes of the registered entity types and sequences, installed or checked before the context is ready. */
  @Bean
  def entityIndexes(clients: ElasticsearchClients, settings: ElasticsearchSettings): ResourceIO[EntityIndexes] = {
    val indexes = EntityIndexes.registered(IndexInstaller(clients), settings)
    Resource.eval(indexes.prepare.as(indexes))
  }

  /** The repositories of all entity types. */
  @Bean
  def entityRepository(
    clients:   ElasticsearchClients,
    indexes:   EntityIndexes,
    hierarchy: Option[AccessHierarchy],
    actor:     Option[EntityActor],
    listeners: List[EntityChangeListener],
    caches:    EntityCaches
  ): EntityRepository =
    ElasticsearchEntityRepository(
      clients,
      hierarchy.getOrElse(AccessHierarchy.flat),
      actor.getOrElse(EntityActor.none),
      listeners,
      caches
    )

  /** The caches of the registered entity types that ask for one, with the settings of `coilix.caches`. */
  @Bean
  def entityCaches(settings: Option[CachesSettings], registry: Option[CacheRegistry], cluster: Option[Cluster])
    : ResourceIO[EntityCaches] =
    EntityCaches.resource(
      Entities.all,
      settings.getOrElse(CachesSettings()),
      registry.getOrElse(CacheRegistry()),
      ReplicaBroadcast(cluster)
    )

  /** Removes the documents written by other replicas from the caches. */
  @Bean
  def evictDocumentsHandler(caches: EntityCaches): EvictDocumentsHandler = EvictDocumentsHandler(caches)

  /** The numbers of sequences taken in advance by this replica. */
  @Bean
  def sequenceBlocks: IO[SequenceBlocks] = SequenceBlocks.create

  /** Drops the numbers taken in advance from counters that other replicas reset. */
  @Bean
  def discardNumbersHandler(blocks: SequenceBlocks): DiscardNumbersHandler = DiscardNumbersHandler(blocks)

  /** The numbers of sequences, given out once the index of their counters is ready. */
  @Bean
  def sequences(
    clients: ElasticsearchClients,
    indexes: EntityIndexes,
    blocks:  SequenceBlocks,
    cluster: Option[Cluster]
  ): SystemSequences =
    ElasticsearchSequences(clients, blocks, ReplicaBroadcast(cluster))
}
