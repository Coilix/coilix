package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.syntax.all.*
import cats.syntax.all.*
import dev.coilix.entity.BulkItem
import dev.coilix.entity.Change
import dev.coilix.entity.ChangeKind
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityType
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Stored
import io.circe.ACursor
import io.circe.Json
import scala.concurrent.duration.DurationLong
import scala.concurrent.duration.FiniteDuration

/**
 * Writes documents with bulk requests: in batches limited by documents and bytes, sent a few at the same time, and sends again
 * only the documents that a busy cluster rejected. A document that already exists, or was changed since it was read, is an
 * error of its own item; any other failure of a document fails the write.
 */
case class BulkWriter[E <: Entity](entityType: EntityType[E, ?], context: RepositoryContext) {

  /** Writes `operations` and gives the item of each, in their order. */
  def write(operations: List[BulkOperation[E]]): IO[List[BulkItem[E]]] =
    operations.traverse(prepared).flatMap { lines =>
      batchesOf(lines).parTraverseN(settings.bulk.parallelism)(sent(_, 1)).map(_.flatten)
    }

  private def client: ElasticsearchClient = context.client

  private def settings: ElasticsearchClusterSettings = client.settings

  private def prepared(operation: BulkOperation[E]): IO[BulkLines[E]] =
    IO.fromEither(
      DocumentCodec
        .sourceOf(entityType, operation.id, operation.entity, operation.document)
        .leftMap(reason => ElasticsearchException(client.name, s"bulk ${entityType.name}", 0, reason))
    ).map(source => BulkLines(operation, actionOf(operation), source))

  private def actionOf(operation: BulkOperation[E]): Json =
    Json.obj(
      operation.action -> Json.fromFields(
        List("_index" -> Json.fromString(operation.target), "_id" -> Json.fromString(operation.id)) ++
          operation.revision.toList.flatMap(revision =>
            List("if_seq_no" -> Json.fromLong(revision.sequenceNumber), "if_primary_term" -> Json.fromLong(revision.primaryTerm))
          )
      )
    )

  private def batchesOf(lines: List[BulkLines[E]]): List[List[BulkLines[E]]] =
    lines.foldLeft(List.empty[(List[BulkLines[E]], Long)]) { (batches, line) =>
      batches match {
        case (batch, bytes) :: rest if fits(batch, bytes, line) => (batch :+ line, bytes + line.bytes) :: rest
        case _                                                  => (List(line), line.bytes) :: batches
      }
    }.reverse.map(_._1)

  private def fits(batch: List[BulkLines[E]], bytes: Long, line: BulkLines[E]): Boolean =
    batch.sizeIs < settings.bulk.maxDocuments && bytes + line.bytes <= settings.bulk.maxBytes

  private def sent(batch: List[BulkLines[E]], attempt: Int): IO[List[BulkItem[E]]] =
    requested(batch).flatMap { items =>
      val outcomes = batch.zip(items)
      val busy     = outcomes.collect { case (line, item) if statusOf(item) == 429 && attempt < settings.retry.maxAttempts => line }
      retried(busy, attempt).flatMap(again =>
        outcomes.traverse((line, item) => again.get(line.operation.id).fold(itemOf(line, item))(IO.pure))
      )
    }

  private def retried(busy: List[BulkLines[E]], attempt: Int): IO[Map[String, BulkItem[E]]] =
    if (busy.isEmpty) {
      IO.pure(Map.empty)
    } else {
      client.metrics.retried(client.name, labels, "rejected") *> IO.sleep(delayOf(attempt)) *>
        sent(busy, attempt + 1).map(items => busy.map(_.operation.id).zip(items).toMap)
    }

  private def delayOf(attempt: Int): FiniteDuration =
    math.min(settings.retry.initialDelay.toMillis * (1L << math.min(attempt - 1, 20)), settings.retry.maxDelay.toMillis).millis

  private def requested(batch: List[BulkLines[E]]): IO[List[Json]] = {
    val request = RestRequest("POST", "/_bulk", body = Some(RestBody.Lines(batch.flatMap(line => List(line.action, line.source)))))
      .withParameter("refresh", settings.refresh.parameter)
    client.write(labels)(
      request
    ).guarantee(evicted(batch)).flatMap(client.successful(request)).map(_.cursor.downField("items").as[List[Json]].getOrElse(Nil))
  }

  private def evicted(batch: List[BulkLines[E]]): IO[Unit] =
    context.caches.evict(entityType, batch.map(_.operation.id))

  private def labels: RequestLabels = RequestLabels(entityType.name, "bulk")

  private def resultOf(item: Json): ACursor =
    item.asObject.flatMap(_.values.headOption).getOrElse(Json.obj()).hcursor

  private def statusOf(item: Json): Int = resultOf(item).downField("status").as[Int].getOrElse(0)

  private def itemOf(line: BulkLines[E], item: Json): IO[BulkItem[E]] = {
    val result = resultOf(item)
    val status = statusOf(item)
    client.metrics.bulkItem(client.name, entityType.name, RestResponse(status, Json.Null).outcome) *> {
      if (status >= 200 && status < 300) written(line, result)
      else if (status == 409) IO.pure(BulkItem(line.operation.id, Left(conflictOf(line.operation))))
      else IO.raiseError(ElasticsearchException(
        client.name,
        s"bulk ${entityType.name}",
        status,
        RestResponse(status, result.focus.getOrElse(Json.Null)).errorReason
      ))
    }
  }

  private def written(line: BulkLines[E], result: ACursor): IO[BulkItem[E]] = {
    val operation = line.operation
    val stored    = Stored(
      operation.entity,
      operation.document.copy(revision = DocumentCodec.revisionOf(result), index = result.downField("_index").as[String].toOption)
    )
    val kind      = if (operation.before.isEmpty) ChangeKind.Created else ChangeKind.Updated
    context.published(Change(entityType, kind, operation.before, Some(stored))).map(change => BulkItem(operation.id, Right(change)))
  }

  private def conflictOf(operation: BulkOperation[E]): RepositoryError =
    operation.revision.fold[RepositoryError](RepositoryError.AlreadyExists(entityType.name, operation.id))(revision =>
      RepositoryError.ConcurrentModification(entityType.name, operation.id, revision)
    )
}
