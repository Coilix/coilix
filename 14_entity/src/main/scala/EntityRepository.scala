package dev.coilix.entity

import cats.effect.IO
import dev.coilix.common.EitherIO

/**
 * The documents of every registered entity type in the store of the application, each in the cluster its type names. An
 * operation on an entity or an identifier takes the type from it, and a search names the type:
 *
 * ```scala
 * for {
 *   id      <- EitherT.liftF(OrderId.newId)
 *   created <- entities.insert(Order(id, workshop, Nil))
 *   changed <- entities.modify(id)(_.addLine(line))
 *   open    <- entities.search(Order, Search(Order.status === OrderStatus.Open))
 * } yield open
 * ```
 *
 * Every write checks the revision of the document, so a write based on an older read fails with
 * [[dev.coilix.entity.RepositoryError.ConcurrentModification]] instead of overwriting a change made in between.
 */
trait EntityRepository {

  /** The document with the identifier. */
  def get(id: EntityId): IO[Option[Stored[id.Target]]]

  /** The documents with the identifiers that exist, in the order of the identifiers. */
  def getMany[E <: Entity](ids: List[EntityId.Of[E]]): IO[List[Stored[E]]]

  /** Writes a new document; fails with [[dev.coilix.entity.RepositoryError.AlreadyExists]] when its identifier is taken. */
  def insert(entity: Entity): EitherIO[RepositoryError, Change[entity.Self]]

  /** Writes the changed entity of a document read before, if the document still has the revision of that read. */
  def update[E <: Entity.Of[E]](stored: Stored[E]): EitherIO[RepositoryError, Change[E]]

  /**
   * Reads the document, changes it with `change` and writes it, reading and changing it again when someone else changed it
   * in between, up to the number of attempts of the store.
   */
  def modifyStored(id: EntityId)(change: Stored[id.Target] => id.Target): EitherIO[RepositoryError, Change[id.Target]]

  /** Reads the entity, changes it with `change` and writes it, like [[dev.coilix.entity.EntityRepository.modifyStored]]. */
  final def modify(id: EntityId)(change: id.Target => id.Target): EitherIO[RepositoryError, Change[id.Target]] =
    modifyStored(id)(stored => change(stored.entity))

  /** Removes a document read before, if it still has the revision of that read. */
  def delete[E <: Entity.Of[E]](stored: Stored[E]): EitherIO[RepositoryError, Change[E]]

  /** A page of the documents of `entityType` matching the search. */
  def search[E <: Entity](entityType: EntityType[E, ?], search: Search): EitherIO[RepositoryError, PageResult[E]]

  /**
   * A page of the documents of several entity types of one cluster matching the search, sorted together. The types are named
   * by the call, and `T` is what they have in common, such as a trait their entities extend, so each item is a `T` and knows
   * its own type through `entity.entityType`:
   *
   * ```scala
   * entities.searchAll[Tracked](List(Order, Payment), Search(Tracked.status === WorkStatus.Open))
   * ```
   *
   * The query and the sort may use every field that all the types map the same way: the fields of a common trait, and the
   * fields of the framework under `document`. A field that one of the types lacks or maps otherwise fails the search with
   * [[dev.coilix.entity.RepositoryError.FieldNotShared]], because a store would quietly leave the documents of that type out.
   * A native query is sent as it is, without this check.
   *
   * @return
   *   [[dev.coilix.entity.RepositoryError.NoEntityTypes]] for an empty list and
   *   [[dev.coilix.entity.RepositoryError.ClustersDiffer]] for types of different clusters
   */
  def searchAll[T <: Entity](entityTypes: List[EntityType[? <: T, ?]], search: Search): EitherIO[RepositoryError, PageResult[T]]

  /** The number of documents of `entityType` matching the query. */
  def count(entityType: EntityType[?, ?], query: Query): IO[Long]

  /**
   * Every document of `entityType` matching the query, in the order of `sort`, read in batches from one point in time of
   * the store, which is released when the stream ends, also by an error or a cancellation.
   */
  def stream[E <: Entity](entityType: EntityType[E, ?], query: Query, sort: List[Sort] = Nil): fs2.Stream[IO, Stored[E]]

  /** Writes new documents in batches; each item says whether its document was written. */
  def insertAll[E <: Entity.Of[E]](entities: List[E]): IO[List[BulkItem[E]]]

  /** Writes documents in batches, creating or replacing them without checking revisions. */
  def upsertAll[E <: Entity.Of[E]](entities: List[E]): IO[List[BulkItem[E]]]

  /** Writes the entities of a stream of `entityType` in batches, creating or replacing them, and emits the result of each. */
  def sink[E <: Entity](entityType: EntityType[E, ?]): fs2.Pipe[IO, E, BulkItem[E]]
}
