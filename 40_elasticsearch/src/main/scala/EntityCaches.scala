package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Ref
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.cache.CacheOptions
import dev.coilix.cache.CacheRegistry
import dev.coilix.cache.CacheSettings
import dev.coilix.cache.CachesSettings
import dev.coilix.cache.CaffeineCache
import dev.coilix.common.ResourceIO
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityCache
import dev.coilix.entity.EntityType
import dev.coilix.entity.Stored
import scala.concurrent.duration.Duration
import scala.concurrent.duration.FiniteDuration

/**
 * The caches of the entity types that ask for one with [[dev.coilix.entity.EntityType.cache]]. Each is named
 * `entity:<type>`, so its metrics are those of any other cache, and `coilix.caches` changes the size and the time to live
 * given in the code:
 *
 * ```yaml
 * coilix.caches:
 *   "entity:service-order":
 *     max-size: 50000
 * ```
 *
 * @param caches
 *   the caches by the names of their entity types
 * @param replicas
 *   tells the other replicas which documents were written
 */
case class EntityCaches(caches: Map[String, DocumentCache[?]], replicas: ReplicaBroadcast) {

  /** The cache of `entityType`, when it has one. */
  def of[E <: Entity](entityType: EntityType[E, ?]): Option[DocumentCache[E]] =
    caches.get(entityType.name).map(EntityCaches.typed[E])

  /** Removes the documents from the cache of `entityType` on this replica and then on the others. */
  def evict(entityType: EntityType[?, ?], ids: List[String]): IO[Unit] =
    IO.whenA(caches.contains(entityType.name) && ids.nonEmpty)(
      evictHere(entityType.name, ids) *> replicas.send(ElasticsearchEndpoints.Evict, EvictDocuments(entityType.name, ids))
    )

  /** Removes the documents from the cache of the entity type `entity` on this replica only. */
  def evictHere(entity: String, ids: List[String]): IO[Unit] =
    caches.get(entity).traverse_(_.evict(ids))
}

/** Opening of the caches. */
object EntityCaches {

  /** No caches, so every read goes to the cluster. */
  val none: EntityCaches = EntityCaches(Map.empty, ReplicaBroadcast(None))

  /** The caches of those of `types` that ask for one, open while the resource is. */
  def resource(
    types:    List[EntityType[?, ?]],
    settings: CachesSettings,
    registry: CacheRegistry,
    replicas: ReplicaBroadcast
  ): ResourceIO[EntityCaches] =
    types
      .flatMap(entityType => entityType.cache.map(cache => (entityType, cache)))
      .traverse((entityType, cache) => opened(entityType, cache, settings, registry).map(entityType.name -> _))
      .map(caches => EntityCaches(caches.toMap, replicas))

  /** The name of the cache of `entityType`, which is also its section under `coilix.caches`. */
  def nameOf(entityType: EntityType[?, ?]): String = s"entity:${entityType.name}"

  /** The settings of `configured` with the size and the time to live of `cache` where it has none. */
  def settingsOf(cache: EntityCache, configured: CacheSettings): CacheSettings =
    configured.copy(
      timeToLive = configured.timeToLive.orElse(Some(cache.ttl)),
      maxSize    = configured.maxSize.orElse(Some(cache.maxSize))
    )

  private def opened(
    entityType: EntityType[?, ?],
    cache:      EntityCache,
    settings:   CachesSettings,
    registry:   CacheRegistry
  ): ResourceIO[DocumentCache[?]] = {
    val name    = nameOf(entityType)
    val options = CacheOptions[String, Option[Stored[Entity]]](timeToLive = missingAtOnce)
    for {
      documents <- CaffeineCache.resource(name, settingsOf(cache, settings.of(name)), options, registry)
      evictions <- Resource.eval(Ref.of[IO, Long](0L))
    } yield DocumentCache[Entity](documents, evictions)
  }

  private def missingAtOnce(document: Option[Stored[Entity]]): Option[FiniteDuration] =
    if (document.isEmpty) Some(Duration.Zero) else None

  /**
   * The cache as the cache of `E`. It is safe because the caches are kept by the names of their entity types, which are
   * unique, so only documents read for an `EntityType[E, ?]` are put into the cache under its name.
   */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def typed[E <: Entity](cache: DocumentCache[?]): DocumentCache[E] = cache.asInstanceOf[DocumentCache[E]]
}
