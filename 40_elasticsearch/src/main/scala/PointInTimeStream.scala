package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.entity.Query
import dev.coilix.entity.Sort
import fs2.Chunk
import fs2.Stream
import io.circe.Json

/**
 * Reads every hit of a query in batches over a point in time, so the stream sees the documents as they were when it started.
 * The point in time is closed when the stream ends, fails or is interrupted.
 */
case class PointInTimeStream(client: ElasticsearchClient, index: EntityIndex, labels: RequestLabels) {

  /** The hits of `query` sorted by `sorts`, which must end with a unique field. */
  def stream(query: Query, sorts: List[Sort]): Stream[IO, Json] =
    Stream.resource(opened).flatMap {
      case None     => Stream.empty
      case Some(id) => batches(id, query, sorts)
    }

  private def keepAlive: String = s"${client.settings.stream.keepAlive.toSeconds.max(1)}s"

  private def batchSize: Int = client.settings.stream.batchSize

  private def opened: Resource[IO, Option[String]] =
    Resource.make(open)(_.fold(IO.unit)(close))

  private def open: IO[Option[String]] = {
    val request = RestRequest("POST", s"/${index.alias}/_pit").withParameter("keep_alive", keepAlive)
    client.read(labels)(request).flatMap { response =>
      if (response.status == 404) IO.pure(None)
      else client.successful(request)(response).map(_.cursor.downField("id").as[String].toOption)
    }
  }

  private def close(id: String): IO[Unit] =
    client.read(labels)(RestRequest.json("DELETE", "/_pit", Json.obj("id" -> Json.fromString(id)))).void

  private def batches(id: String, query: Query, sorts: List[Sort]): Stream[IO, Json] =
    Stream.unfoldChunkEval[IO, Option[(String, Option[Json])], Json](Some((id, None))) {
      case None               => IO.pure(None)
      case Some((pit, after)) => batch(pit, query, sorts, after).map(Some(_))
    }

  private def batch(pit: String, query: Query, sorts: List[Sort], after: Option[Json])
    : IO[(Chunk[Json], Option[(String, Option[Json])])] = {
    val request = RestRequest.json("POST", "/_search", bodyOf(pit, query, sorts, after))
    client.read(labels)(request).flatMap(client.successful(request)).map { response =>
      val hits = response.cursor.downField("hits").downField("hits").as[List[Json]].getOrElse(Nil)
      val next = response.cursor.downField("pit_id").as[String].getOrElse(pit)
      (Chunk.from(hits), Option.when(hits.size == batchSize)((next, hits.lastOption.flatMap(_.hcursor.downField("sort").focus))))
    }
  }

  private def bodyOf(pit: String, query: Query, sorts: List[Sort], after: Option[Json]): Json =
    Json.fromFields(
      List(
        "pit"   -> Json.obj("id" -> Json.fromString(pit), "keep_alive" -> Json.fromString(keepAlive)),
        "size"  -> Json.fromInt(batchSize),
        "query" -> QueryJson.query(query),
        "sort"  -> QueryJson.sorts(sorts)
      ) ++ after.map("search_after" -> _).toList
    )
}
