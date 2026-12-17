package dev.coilix.elasticsearch

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.entity.Sequence
import io.circe.Json
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * The index `<prefix>-sequences` of a cluster, which holds one document for each counter of the sequences of that cluster.
 * It has one shard, because a counter is always read and changed by its key.
 */
case class SequenceIndex(clients: ElasticsearchClients) {

  /** Creates the index in the cluster of `sequence` when it is missing. */
  def install(sequence: Sequence): EitherIO[ElasticsearchStartupError, Unit] =
    clientOf(sequence).semiflatMap(client => exists(client).flatMap(present => IO.unlessA(present)(create(client))))

  /** Checks that the cluster of `sequence` has the index. */
  def check(sequence: Sequence): EitherIO[ElasticsearchStartupError, Unit] =
    clientOf(sequence).flatMap { client =>
      val missing = ElasticsearchStartupError.MissingSequenceIndex(client.name, SequenceIndex.nameOf(client))
      EitherT(exists(client).map(Either.cond(_, (), missing)))
    }

  private def clientOf(sequence: Sequence): EitherIO[ElasticsearchStartupError, ElasticsearchClient] =
    EitherT.fromOption[IO](
      clients.find(sequence.cluster),
      ElasticsearchStartupError.UnknownCluster(s"Sequence ${sequence.name}", sequence.cluster, clients.names)
    )

  private def exists(client: ElasticsearchClient): IO[Boolean] = {
    val request = RestRequest("HEAD", s"/${SequenceIndex.nameOf(client)}")
    client.read(RequestLabels.raw("sequence-exists"))(request).flatMap { response =>
      if (response.status == 404) IO.pure(false) else client.successful(request)(response).as(true)
    }
  }

  private def create(client: ElasticsearchClient): IO[Unit] = {
    val request = RestRequest.json("PUT", s"/${SequenceIndex.nameOf(client)}", SequenceIndex.definition)
    client.write(RequestLabels.raw("sequence-create-index"))(request).flatMap { response =>
      if (response.status == 400 && response.errorReason.startsWith("resource_already_exists_exception")) IO.unit
      else client.successful(request)(response).void
    }
  }
}

/** The names and the definition of the index. */
object SequenceIndex {

  /** The field of the last number given out by a counter. */
  val ValueField: String = "value"

  /** The name of the index in the cluster of `client`. */
  def nameOf(client: ElasticsearchClient): String = client.indexName("sequences")

  /** The path of `endpoint`, such as `_doc`, for the document of `counter`, whose key may hold any characters. */
  def pathOf(client: ElasticsearchClient, endpoint: String, counter: String): String =
    s"/${nameOf(client)}/$endpoint/${encoded(counter)}"

  private val definition: Json =
    Json.obj(
      "settings" -> Json.obj("number_of_shards" -> Json.fromInt(1)),
      "mappings" -> Json.obj(
        "dynamic"    -> Json.fromString("strict"),
        "properties" -> Json.obj(ValueField -> Json.obj("type" -> Json.fromString("long")))
      )
    )

  private def encoded(counter: String): String =
    URLEncoder.encode(counter, StandardCharsets.UTF_8).replace("+", "%20")
}
