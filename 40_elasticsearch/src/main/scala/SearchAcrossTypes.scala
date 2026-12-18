package dev.coilix.elasticsearch

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityType
import dev.coilix.entity.PageResult
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.Stored
import io.circe.Json

/**
 * A search of several entity types of one cluster in one request to the aliases of all of them, whose hits are read by the
 * type that owns the index of each hit.
 *
 * @param entityTypes
 *   the types, all of the cluster of `context`
 */
case class SearchAcrossTypes[T <: Entity](entityTypes: List[EntityType[? <: T, ?]], context: RepositoryContext) {

  /** A page of the documents of the types matching the search, sorted together. */
  def search(search: Search): EitherIO[RepositoryError, PageResult[T]] =
    EitherT.fromEither[IO](SharedFields.unshared(entityTypes, search).toLeft(()))
      .flatMap(_ => EitherT.fromEither[IO](SearchBody.of(label, search)))
      .semiflatMap(body => searched(body, search))

  private def client: ElasticsearchClient = context.client

  private def label: String = entityTypes.map(_.name).mkString(",")

  private def byAlias: Map[String, EntityType[? <: T, ?]] =
    entityTypes.map(entityType => client.indexName(entityType.name) -> entityType).toMap

  private def searched(body: Json, search: Search): IO[PageResult[T]] = {
    val request = RestRequest
      .json("POST", s"/${byAlias.keys.toList.sorted.mkString(",")}/_search", body)
      .withParameter("ignore_unavailable", "true")
      .withParameter("allow_no_indices", "true")
    client.read(RequestLabels(label, "search-all"))(request).flatMap(client.successful(request)).flatMap { response =>
      val hits  = response.cursor.downField("hits").downField("hits").as[List[Json]].getOrElse(Nil)
      val total = response.cursor.downField("hits").downField("total").downField("value").as[Long].getOrElse(hits.size.toLong)
      hits.traverse(storedOf).map(items => PageResult(items, SearchBody.nextOf(search.page, hits), total))
    }
  }

  private def storedOf(hit: Json): IO[Stored[T]] = {
    val index = hit.hcursor.downField("_index").as[String].getOrElse("")
    val read  = IndexOwner.of(byAlias.keys.toList, index).flatMap(byAlias.get) match {
      case Some(entityType) => DocumentCodec.storedOf(entityType, hit).map(stored => Stored[T](stored.entity, stored.document))
      case None             => Left(s"The index $index belongs to none of the types $label")
    }
    IO.fromEither(read.leftMap(reason => ElasticsearchException(client.name, s"search-all $label", 200, reason)))
  }
}
