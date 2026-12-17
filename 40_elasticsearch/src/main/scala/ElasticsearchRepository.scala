package dev.coilix.elasticsearch

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.entity.BulkItem
import dev.coilix.entity.Change
import dev.coilix.entity.ChangeKind
import dev.coilix.entity.DocumentInfo
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType
import dev.coilix.entity.PageResult
import dev.coilix.entity.Query
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Revision
import dev.coilix.entity.Search
import dev.coilix.entity.Sort
import dev.coilix.entity.Stored
import io.circe.Json
import java.time.Instant

/**
 * The operations of [[dev.coilix.elasticsearch.ElasticsearchEntityRepository]] on one entity type. Writes check the revision that was read, so a change made by someone else
 * in between is a [[dev.coilix.entity.RepositoryError.ConcurrentModification]] instead of being overwritten; searches always
 * end their sort with the identifier, so cursors neither skip nor repeat documents with equal sort values.
 */
case class ElasticsearchRepository[E <: Entity](entityType: EntityType[E, ?], context: RepositoryContext, index: EntityIndex) {

  /** The document with the identifier, from the cache of the type when it has one. */
  def get(id: EntityId): IO[Option[Stored[E]]] =
    context.caches.of(entityType).fold(read(id))(_.get(id)(read(id)))

  /** The document with the identifier, always from the cluster. */
  def read(id: EntityId): IO[Option[Stored[E]]] = {
    val request = RestRequest("GET", s"/${index.indexOf(id)}/_doc/${id.value}")
    client.read(labels("get"))(request).flatMap { response =>
      if (response.status == 404) IO.pure(None) else client.successful(request)(response).flatMap(found(request, _))
    }
  }

  /** The documents with the identifiers that exist, in the order of the identifiers. */
  def getMany(ids: List[EntityId]): IO[List[Stored[E]]] =
    context.caches.of(entityType).fold(fetched(ids))(_.getMany(ids)(fetched))

  /** Writes a new document. */
  def insert(entity: E): EitherIO[RepositoryError, Change[E]] = {
    val id = entity.id
    EitherT.liftF(documentFor(entity, None)).flatMap { document =>
      written(id, entity, document, index.indexOf(id), None, RepositoryError.AlreadyExists(entityType.name, id.value))
    }.semiflatMap(stored => context.published(Change(entityType, ChangeKind.Created, None, Some(stored))))
  }

  /** Writes the changed entity of a document read before, if it still has the revision of that read. */
  def update(stored: Stored[E]): EitherIO[RepositoryError, Change[E]] = {
    val id = stored.entity.id
    revisionOf(stored, id).flatMap { revision =>
      EitherT.liftF(documentFor(stored.entity, Some(stored.document))).flatMap { document =>
        val conflict = RepositoryError.ConcurrentModification(entityType.name, id.value, revision)
        written(id, stored.entity, document, targetOf(stored, id), Some(revision), conflict)
      }
    }.semiflatMap(after => context.published(Change(entityType, ChangeKind.Updated, Some(stored), Some(after))))
  }

  /**
   * Reads the document, changes it and writes it, again on a conflict, up to the attempts of the cluster; only the first read
   * may come from the cache.
   */
  def modifyStored(id: EntityId)(change: Stored[E] => E): EitherIO[RepositoryError, Change[E]] =
    EitherT(modified(id, change, 1))

  /** Removes a document read before, if it still has the revision of that read. */
  def delete(stored: Stored[E]): EitherIO[RepositoryError, Change[E]] = {
    val id = stored.entity.id
    revisionOf(stored, id).flatMap(revision => EitherT(deleted(stored, id, revision)))
  }

  /** A page of the documents matching the search. */
  def search(search: Search): EitherIO[RepositoryError, PageResult[E]] =
    EitherT.fromEither[IO](SearchBody.of(entityType, search)).semiflatMap(body => searched(body, search))

  /** The number of documents matching the query. */
  def count(query: Query): IO[Long] = {
    val request = RestRequest.json("POST", s"/${index.alias}/_count", Json.obj("query" -> QueryJson.query(query)))
    client.read(labels("count"))(request).flatMap { response =>
      if (response.status == 404) IO.pure(0L)
      else client.successful(request)(response).map(_.cursor.downField("count").as[Long].getOrElse(0L))
    }
  }

  /** Every document matching the query, read from one point in time. */
  def stream(query: Query, sort: List[Sort]): fs2.Stream[IO, Stored[E]] =
    PointInTimeStream(client, index, labels("stream")).stream(query, Sort.withIdLast(sort)).evalMap(hit =>
      storedOrFail("stream", hit)
    )

  /** Writes new documents in batches. */
  def insertAll(entities: List[E]): IO[List[BulkItem[E]]] =
    entities.traverse(entity =>
      documentFor(entity, None).map(document => BulkOperation.create(entityType, index, entity, document))
    )
      .flatMap(bulk.write)

  /** Writes documents in batches, creating or replacing them. */
  def upsertAll(entities: List[E]): IO[List[BulkItem[E]]] =
    fetched(entities.map(_.id)).flatMap { existing =>
      val byId = existing.map(stored => stored.entity.id.value -> stored).toMap
      entities.traverse(entity => upsertOf(entity, byId.get(entity.id.value))).flatMap(bulk.write)
    }

  /** Writes the entities of a stream in batches. */
  def sink: fs2.Pipe[IO, E, BulkItem[E]] =
    _.chunkN(client.settings.bulk.maxDocuments).evalMap(chunk => upsertAll(chunk.toList)).flatMap(fs2.Stream.emits)

  /** The stored entity of a hit, or an [[dev.coilix.elasticsearch.ElasticsearchException]] when it cannot be read. */
  def storedOrFail(operation: String, hit: Json): IO[Stored[E]] =
    IO.fromEither(
      DocumentCodec.storedOf(entityType, hit).leftMap(reason =>
        ElasticsearchException(client.name, s"$operation ${index.alias}", 200, reason)
      )
    )

  private def client: ElasticsearchClient = context.client

  private def bulk: BulkWriter[E] = BulkWriter(entityType, context)

  private def labels(operation: String): RequestLabels = RequestLabels(entityType.name, operation)

  private def found(request: RestRequest, response: RestResponse): IO[Option[Stored[E]]] =
    if (response.cursor.downField("found").as[Boolean].getOrElse(false)) storedOrFail(request.path, response.body).map(Some(_))
    else IO.pure(None)

  private def fetched(ids: List[EntityId]): IO[List[Stored[E]]] =
    if (ids.isEmpty) IO.pure(Nil) else requested(ids)

  private def requested(ids: List[EntityId]): IO[List[Stored[E]]] = {
    val documents = ids.map(id => Json.obj("_index" -> Json.fromString(index.indexOf(id)), "_id" -> Json.fromString(id.value)))
    val request   = RestRequest.json("POST", "/_mget", Json.obj("docs" -> Json.fromValues(documents)))
    client.read(labels("mget"))(request).flatMap(client.successful(request)).flatMap { response =>
      val docs = response.cursor.downField("docs").as[List[Json]].getOrElse(Nil)
      docs.filter(_.hcursor.downField("found").as[Boolean].getOrElse(false)).traverse(storedOrFail("mget", _))
    }
  }

  private def documentFor(entity: E, previous: Option[DocumentInfo]): IO[DocumentInfo] =
    if (entityType.documentFields) {
      (IO.realTime, context.actor.current, context.hierarchy.accessOf(entityType, entity)).mapN { (now, author, access) =>
        val time = Instant.ofEpochMilli(now.toMillis)
        DocumentInfo(
          previous.flatMap(_.createdAt).orElse(Some(time)),
          previous.fold(author)(_.createdBy),
          Some(time),
          author,
          Some(access),
          None,
          None
        )
      }
    } else {
      IO.pure(DocumentInfo.empty)
    }

  private def evicted(id: EntityId): IO[Unit] = context.caches.evict(entityType, List(id.value))

  private def revisionOf(stored: Stored[E], id: EntityId): EitherIO[RepositoryError, Revision] =
    EitherT.fromOption[IO](stored.document.revision, RepositoryError.MissingRevision(entityType.name, id.value))

  private def targetOf(stored: Stored[E], id: EntityId): String =
    stored.document.index.getOrElse(index.indexOf(id))

  private def written(
    id:       EntityId,
    entity:   E,
    document: DocumentInfo,
    target:   String,
    revision: Option[Revision],
    conflict: RepositoryError
  ): EitherIO[RepositoryError, Stored[E]] =
    EitherT(sourceOf(id, entity, document).flatMap { source =>
      val endpoint = if (revision.isEmpty) "_create" else "_doc"
      val request  = writeRequest(RestRequest.json("PUT", s"/$target/$endpoint/${id.value}", source), revision)
      client.write(labels(if (revision.isEmpty) "insert" else "update"))(request).guarantee(evicted(id)).flatMap(response =>
        if (response.status == 409) IO.pure(Left(conflict))
        else client.successful(request)(response).map(ok => Right(storedAfter(entity, document, ok)))
      )
    })

  private def sourceOf(id: EntityId, entity: E, document: DocumentInfo): IO[Json] =
    IO.fromEither(
      DocumentCodec.sourceOf(entityType, id.value, entity, document)
        .leftMap(reason => ElasticsearchException(client.name, s"write ${index.alias}", 0, reason))
    )

  private def writeRequest(request: RestRequest, revision: Option[Revision]): RestRequest =
    request
      .withParameter("refresh", client.settings.refresh.parameter)
      .withParameter("if_seq_no", revision.map(_.sequenceNumber.toString))
      .withParameter("if_primary_term", revision.map(_.primaryTerm.toString))

  private def storedAfter(entity: E, document: DocumentInfo, response: RestResponse): Stored[E] =
    Stored(
      entity,
      document.copy(
        revision = DocumentCodec.revisionOf(response.cursor),
        index    = response.cursor.downField("_index").as[String].toOption
      )
    )

  private def modified(id: EntityId, change: Stored[E] => E, attempt: Int): IO[Either[RepositoryError, Change[E]]] =
    (if (attempt == 1) get(id) else read(id)).flatMap {
      case None         => IO.pure(Left(RepositoryError.NotFound(entityType.name, id.value)))
      case Some(stored) => update(stored.withEntity(change(stored))).value.flatMap(retriedOnConflict(id, change, attempt, _))
    }

  private def retriedOnConflict(
    id:      EntityId,
    change:  Stored[E] => E,
    attempt: Int,
    result:  Either[RepositoryError, Change[E]]
  ): IO[Either[RepositoryError, Change[E]]] =
    result match {
      case Left(_: RepositoryError.ConcurrentModification) if attempt < client.settings.modifyAttempts =>
        client.metrics.retried(client.name, labels("modify"), "conflict") *> modified(id, change, attempt + 1)
      case other                                                                                       => IO.pure(other)
    }

  private def deleted(stored: Stored[E], id: EntityId, revision: Revision): IO[Either[RepositoryError, Change[E]]] = {
    val request = writeRequest(RestRequest("DELETE", s"/${targetOf(stored, id)}/_doc/${id.value}"), Some(revision))
    client.write(labels("delete"))(request).guarantee(evicted(id)).flatMap { response =>
      response.status match {
        case 404 => IO.pure(Left(RepositoryError.NotFound(entityType.name, id.value)))
        case 409 => IO.pure(Left(RepositoryError.ConcurrentModification(entityType.name, id.value, revision)))
        case _   => client.successful(request)(response) *>
            context.published(Change(entityType, ChangeKind.Deleted, Some(stored), None)).map(Right(_))
      }
    }
  }

  private def searched(body: Json, search: Search): IO[PageResult[E]] = {
    val request = RestRequest.json("POST", s"/${index.alias}/_search", body)
    client.read(labels("search"))(request).flatMap { response =>
      if (response.status == 404) IO.pure(PageResult(Nil, None, 0L))
      else client.successful(request)(response).flatMap(pageOf(_, search))
    }
  }

  private def pageOf(response: RestResponse, search: Search): IO[PageResult[E]] = {
    val hits  = response.cursor.downField("hits").downField("hits").as[List[Json]].getOrElse(Nil)
    val total = response.cursor.downField("hits").downField("total").downField("value").as[Long].getOrElse(hits.size.toLong)
    hits.traverse(storedOrFail("search", _)).map(items => PageResult(items, SearchBody.nextOf(search.page, hits), total))
  }

  private def upsertOf(entity: E, existing: Option[Stored[E]]): IO[BulkOperation[E]] =
    documentFor(entity, existing.map(_.document)).map { document =>
      existing.fold(BulkOperation.create(
        entityType,
        index,
        entity,
        document
      ))(BulkOperation.replace(entityType, index, entity, document, _))
    }
}

/** The operations on entity types. */
object ElasticsearchRepository {

  /** The operations on `entityType` in the cluster of `context`. */
  def of[E <: Entity](entityType: EntityType[E, ?], context: RepositoryContext): ElasticsearchRepository[E] =
    ElasticsearchRepository(entityType, context, EntityIndex.of(entityType, context.client))
}
