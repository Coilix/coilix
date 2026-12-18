package dev.coilix.elasticsearch

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.entity.AccessHierarchy
import dev.coilix.entity.BulkItem
import dev.coilix.entity.Change
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityActor
import dev.coilix.entity.EntityChangeListener
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.EntityType
import dev.coilix.entity.PageResult
import dev.coilix.entity.Query
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.Sort
import dev.coilix.entity.Stored

/**
 * The documents of all entity types on Elasticsearch: each operation goes to the cluster its type names, so one bean serves
 * every type and every cluster. A type with a cache is read by identifier from it, and every write removes the document from
 * the caches of all replicas before it answers.
 *
 * @throws dev.coilix.elasticsearch.NoSuchElasticsearchClusterException
 *   from an operation on a type that names a cluster that is not configured, which the startup check reports earlier
 */
case class ElasticsearchEntityRepository(
  clients:   ElasticsearchClients,
  hierarchy: AccessHierarchy,
  actor:     EntityActor,
  listeners: List[EntityChangeListener],
  caches:    EntityCaches = EntityCaches.none
) extends EntityRepository {

  override def get(id: EntityId): IO[Option[Stored[id.Target]]] =
    of(id.entityType).get(id)

  override def getMany[E <: Entity](ids: List[EntityId.Of[E]]): IO[List[Stored[E]]] =
    ids.headOption.fold(IO.pure(List.empty[Stored[E]]))(first => of(first.entityType).getMany(ids))

  override def insert(entity: Entity): EitherIO[RepositoryError, Change[entity.Self]] =
    of(entity.entityType).insert(entity)

  override def update[E <: Entity.Of[E]](stored: Stored[E]): EitherIO[RepositoryError, Change[E]] =
    of(typeOf(stored.entity)).update(stored)

  override def modifyStored(id: EntityId)(change: Stored[id.Target] => id.Target): EitherIO[RepositoryError, Change[id.Target]] =
    of(id.entityType).modifyStored(id)(change)

  override def delete[E <: Entity.Of[E]](stored: Stored[E]): EitherIO[RepositoryError, Change[E]] =
    of(typeOf(stored.entity)).delete(stored)

  override def search[E <: Entity](entityType: EntityType[E, ?], search: Search): EitherIO[RepositoryError, PageResult[E]] =
    of(entityType).search(search)

  override def searchAll[T <: Entity](
    entityTypes: List[EntityType[? <: T, ?]],
    search:      Search
  ): EitherIO[RepositoryError, PageResult[T]] =
    entityTypes.map(_.cluster).distinct match {
      case Nil            => EitherT.leftT[IO, PageResult[T]](RepositoryError.NoEntityTypes())
      case cluster :: Nil => SearchAcrossTypes(entityTypes, contextOf(cluster)).search(search)
      case clusters       =>
        EitherT.leftT[IO, PageResult[T]](RepositoryError.ClustersDiffer(entityTypes.map(_.name), clusters))
    }

  override def count(entityType: EntityType[?, ?], query: Query): IO[Long] =
    of(entityType).count(query)

  override def stream[E <: Entity](entityType: EntityType[E, ?], query: Query, sort: List[Sort] = Nil): fs2.Stream[IO, Stored[E]] =
    of(entityType).stream(query, sort)

  override def insertAll[E <: Entity.Of[E]](entities: List[E]): IO[List[BulkItem[E]]] =
    entities.headOption.fold(IO.pure(List.empty[BulkItem[E]]))(first => of(typeOf(first)).insertAll(entities))

  override def upsertAll[E <: Entity.Of[E]](entities: List[E]): IO[List[BulkItem[E]]] =
    entities.headOption.fold(IO.pure(List.empty[BulkItem[E]]))(first => of(typeOf(first)).upsertAll(entities))

  override def sink[E <: Entity](entityType: EntityType[E, ?]): fs2.Pipe[IO, E, BulkItem[E]] =
    of(entityType).sink

  /** What the operations on the cluster `name` share. */
  def contextOf(name: String): RepositoryContext =
    RepositoryContext(clients.client(name), hierarchy, actor, listeners, caches)

  private def typeOf[E <: Entity.Of[E]](entity: E): EntityType[E, ?] =
    entity.entityType

  private def of[E <: Entity](entityType: EntityType[E, ?]): ElasticsearchRepository[E] =
    ElasticsearchRepository.of(entityType, contextOf(entityType.cluster))
}
