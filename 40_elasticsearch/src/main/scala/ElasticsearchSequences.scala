package dev.coilix.elasticsearch

import cats.data.NonEmptyList
import cats.effect.IO
import dev.coilix.entity.Sequence
import dev.coilix.entity.SequenceScope
import dev.coilix.entity.SystemSequences
import io.circe.ACursor
import io.circe.Json

/**
 * The [[dev.coilix.entity.Sequences]] on Elasticsearch: each counter is a document of
 * [[dev.coilix.elasticsearch.SequenceIndex]], raised by a script in one step, so replicas never get the same number. A
 * sequence with a block takes the whole block at once and gives its numbers out from memory.
 *
 * @param blocks
 *   the numbers taken in advance by this replica
 * @param replicas
 *   tells the other replicas to drop theirs when a counter is reset; a replica that cannot be reached gives out the rest of
 *   its block first
 */
case class ElasticsearchSequences(clients: ElasticsearchClients, blocks: SequenceBlocks, replicas: ReplicaBroadcast)
    extends SystemSequences {

  override def next(sequence: Sequence)(using scope: SequenceScope): IO[Long] =
    nextBatch(sequence, 1).map(_.head)

  override def nextBatch(sequence: Sequence, count: Int)(using scope: SequenceScope): IO[NonEmptyList[Long]] =
    for {
      _       <- IO.raiseWhen(count < 1)(IllegalArgumentException(s"A batch of $sequence must have at least 1 number, got $count"))
      counter <- counterOf(sequence)
      block   <- blocks.of(counter)
      numbers <- block.evalModify(taken(sequence, counter, count, _))
    } yield numbers

  override def current(sequence: Sequence)(using scope: SequenceScope): IO[Option[Long]] =
    counterOf(sequence).flatMap { counter =>
      val client  = clients.client(sequence.cluster)
      val request = RestRequest("GET", SequenceIndex.pathOf(client, "_doc", counter))
      client.read(RequestLabels.raw("sequence-current"))(request).flatMap { response =>
        if (response.status == 404) IO.pure(None) else valueOf(client, request, response, response.cursor).map(Some(_))
      }
    }

  override def reset(sequence: Sequence, value: Long)(using scope: SequenceScope): IO[Unit] =
    for {
      counter <- counterOf(sequence)
      block   <- blocks.of(counter)
      _       <- block.evalUpdate(_ => written(sequence, counter, value).as(SequenceBlock.empty))
      _       <- replicas.send(ElasticsearchEndpoints.Discard, DiscardNumbers(counter))
    } yield ()

  private def counterOf(sequence: Sequence)(using scope: SequenceScope): IO[String] =
    IO.fromOption(sequence.counterKey(scope))(
      IllegalArgumentException(s"$sequence counts ${sequence.scope}, but $scope lacks the tenant or the organization")
    )

  private def taken(
    sequence: Sequence,
    counter:  String,
    count:    Int,
    block:    SequenceBlock
  ): IO[(SequenceBlock, NonEmptyList[Long])] = {
    val (left, numbers) = block.take(count.toLong)
    val missing         = count - numbers.size
    if (missing == 0) handedOut(sequence, left, numbers, refilled = false)
    else refilled(sequence, counter, numbers, missing)
  }

  private def refilled(
    sequence: Sequence,
    counter:  String,
    numbers:  List[Long],
    missing:  Int
  ): IO[(SequenceBlock, NonEmptyList[Long])] =
    raised(sequence, counter, math.max(missing, sequence.blockSize).toLong).flatMap { fresh =>
      val (left, added) = fresh.take(missing.toLong)
      handedOut(sequence, left, numbers ++ added, refilled = true)
    }

  private def handedOut(
    sequence: Sequence,
    left:     SequenceBlock,
    numbers:  List[Long],
    refilled: Boolean
  ): IO[(SequenceBlock, NonEmptyList[Long])] =
    clients
      .client(sequence.cluster)
      .metrics
      .sequence(sequence.cluster, sequence.name, numbers.size, refilled)
      .as((left, NonEmptyList.fromListUnsafe(numbers)))

  private def raised(sequence: Sequence, counter: String, size: Long): IO[SequenceBlock] = {
    val client  = clients.client(sequence.cluster)
    val request = RestRequest
      .json("POST", SequenceIndex.pathOf(client, "_update", counter), ElasticsearchSequences.raiseBy(size))
      .withParameter("retry_on_conflict", ElasticsearchSequences.ConflictRetries.toString)
      .withParameter("_source", "true")
    attempted(client, request, 1)
      .flatMap(response => valueOf(client, request, response, response.cursor.downField("get")))
      .map(SequenceBlock.endingWith(_, size))
  }

  private def attempted(client: ElasticsearchClient, request: RestRequest, attempt: Int): IO[RestResponse] = {
    val labels = RequestLabels.raw("sequence-raise")
    client.write(labels)(request).flatMap { response =>
      if (response.status == 409 && attempt < client.settings.retry.maxAttempts)
        client.metrics.retried(client.name, labels, "conflict") *> attempted(client, request, attempt + 1)
      else IO.pure(response)
    }
  }

  private def written(sequence: Sequence, counter: String, value: Long): IO[Unit] = {
    val client  = clients.client(sequence.cluster)
    val request = RestRequest.json("PUT", SequenceIndex.pathOf(client, "_doc", counter), ElasticsearchSequences.counterAt(value))
    client.write(RequestLabels.raw("sequence-reset"))(request).flatMap(client.successful(request)).void
  }

  private def valueOf(client: ElasticsearchClient, request: RestRequest, response: RestResponse, document: ACursor): IO[Long] =
    client.successful(request)(response) *> IO.fromEither(
      document.downField("_source").downField(SequenceIndex.ValueField).as[Long].left.map(reason =>
        ElasticsearchException(client.name, s"${request.method} ${request.path}", response.status, reason.getMessage)
      )
    )
}

/** The requests of counters. */
object ElasticsearchSequences {

  /** How many times the cluster itself runs the script again when another replica raised the counter in between. */
  val ConflictRetries: Int = 20

  private val raise: String =
    "ctx._source.value = ((Number) ctx._source.value).longValue() + ((Number) params.size).longValue()"

  private def counterAt(value: Long): Json = Json.obj(SequenceIndex.ValueField -> Json.fromLong(value))

  private def raiseBy(size: Long): Json =
    Json.obj(
      "script" -> Json.obj(
        "lang"   -> Json.fromString("painless"),
        "source" -> Json.fromString(raise),
        "params" -> Json.obj("size" -> Json.fromLong(size))
      ),
      "upsert" -> counterAt(size)
    )
}
