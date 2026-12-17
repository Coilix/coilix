package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Ref
import cats.syntax.all.*
import dev.coilix.cache.Cache
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityId
import dev.coilix.entity.Stored

/**
 * The documents of one entity type read by identifier. A document that does not exist is not kept, and a document evicted
 * while it is being read is not kept either, so a read that started before a write never brings the old document back.
 *
 * @param cache
 *   the documents by their identifiers
 * @param evictions
 *   how many times documents were evicted, which tells a read of many documents that one of them may have changed meanwhile
 */
case class DocumentCache[E <: Entity](cache: Cache[String, Option[Stored[E]]], evictions: Ref[IO, Long]) {

  /** The document with the identifier, read by `read` when it is not kept. */
  def get(id: EntityId)(read: IO[Option[Stored[E]]]): IO[Option[Stored[E]]] =
    cache.getOrLoad(id.value)(read)

  /** The documents that exist, in the order of the identifiers; those not kept are read together by `read`. */
  def getMany(ids: List[EntityId])(read: List[EntityId] => IO[List[Stored[E]]]): IO[List[Stored[E]]] =
    for {
      found  <- ids.distinctBy(_.value).traverse(id => cache.get(id.value).map(document => (id, document.flatten)))
      loaded <- loadedMany(found.collect { case (id, None) => id })(read)
    } yield {
      val byId = (found.flatMap(_._2) ++ loaded).map(stored => DocumentCache.keyOf(stored) -> stored).toMap
      ids.flatMap(id => byId.get(id.value))
    }

  /** Removes the documents with the identifiers. */
  def evict(ids: List[String]): IO[Unit] =
    evictions.update(_ + 1) *> ids.traverse_(cache.invalidate)

  private def loadedMany(missing: List[EntityId])(read: List[EntityId] => IO[List[Stored[E]]]): IO[List[Stored[E]]] =
    if (missing.isEmpty) IO.pure(Nil)
    else evictions.get.flatMap(before => read(missing).flatTap(documents => keptUnlessEvicted(documents, before)))

  private def keptUnlessEvicted(documents: List[Stored[E]], before: Long): IO[Unit] =
    (documents.traverse_(stored => cache.put(DocumentCache.keyOf(stored), Some(stored))) *>
      evictions.get.flatMap(after => IO.unlessA(after == before)(dropped(documents)))).uncancelable

  private def dropped(documents: List[Stored[E]]): IO[Unit] =
    documents.traverse_(stored => cache.invalidate(DocumentCache.keyOf(stored)))
}

/** The keys of cached documents. */
object DocumentCache {

  /** The key of `stored`, the text of its identifier. */
  def keyOf[E <: Entity](stored: Stored[E]): String = stored.entity.id.value
}
