package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Ref
import cats.effect.std.Semaphore
import cats.effect.testkit.TestControl
import cats.syntax.all.*
import com.sksamuel.elastic4s.ElasticRequest
import com.sksamuel.elastic4s.HttpClient
import com.sksamuel.elastic4s.HttpEntity
import com.sksamuel.elastic4s.HttpResponse
import dev.coilix.elasticsearch.shipping.LabelNumbers
import dev.coilix.elasticsearch.shipping.ParcelNumbers
import dev.coilix.entity.SequenceScope
import dev.coilix.metrics.OpenTelemetryMetrics
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

final class ElasticsearchSequencesTest extends CatsEffectSuite {

  /** Raises one counter by `step` for each request after answering the first `conflicts` ones with a conflict. */
  private case class Counter(step: Long, conflicts: Ref[IO, Int], requests: Ref[IO, List[ElasticRequest]]) extends HttpClient[IO] {

    override def send(request: ElasticRequest): IO[HttpResponse] =
      IO.sleep(1.second) *> conflicts.getAndUpdate(left => math.max(left - 1, 0)).flatMap(left =>
        if (left > 0) IO.pure(HttpResponse(409, None, Map.empty)) else raised(request)
      )

    private def raised(request: ElasticRequest): IO[HttpResponse] =
      requests.updateAndGet(_ :+ request).map(sent =>
        HttpResponse(
          200,
          Some(HttpEntity.StringEntity(s"""{"get": {"_source": {"value": ${sent.size * step}}}}""", None)),
          Map.empty
        )
      )

    override def close(): IO[Unit] = IO.unit
  }

  private case class Observed(sequences: ElasticsearchSequences, http: Counter, reader: InMemoryMetricReader) {

    def counted(name: String): Long =
      reader.collectAllMetrics().asScala.filter(_.getName == name).flatMap(_.getLongSumData.getPoints.asScala).map(_.getValue).sum
  }

  private def observed(step: Long, conflicts: Int = 0): IO[Observed] = {
    val reader   = InMemoryMetricReader.create()
    val provider = SdkMeterProvider.builder().registerMetricReader(reader).build()
    val settings = ElasticsearchClusterSettings(List("http://es:9200"), retry = ElasticsearchRetrySettings(maxAttempts = 3))
    for {
      metrics <- ElasticsearchMetrics(OpenTelemetryMetrics(provider.get(OpenTelemetryMetrics.meterName)))
      http    <- (Ref.of[IO, Int](conflicts), Ref.of[IO, List[ElasticRequest]](Nil)).mapN(Counter(step, _, _))
      reads   <- Semaphore[IO](4)
      writes  <- Semaphore[IO](4)
      blocks  <- SequenceBlocks.create
      client   = ElasticsearchClient("default", settings, http, reads, writes, metrics)
    } yield Observed(
      ElasticsearchSequences(ElasticsearchClients(Map("default" -> client)), blocks, ReplicaBroadcast(None)),
      http,
      reader
    )
  }

  test("takes a block once for concurrent calls and counts the numbers and the blocks") {
    TestControl.executeEmbed {
      for {
        observed <- observed(step = 10)
        numbers  <- List.fill(15)(observed.sequences.next(LabelNumbers)(using SequenceScope.global)).parSequence
        sent     <- observed.http.requests.get
      } yield {
        assertEquals(numbers.sorted, (1L to 15L).toList)
        assertEquals(sent.size, 2)
        assertEquals(observed.counted("coilix_sequence_values_total"), 15L)
        assertEquals(observed.counted("coilix_sequence_block_refills_total"), 2L)
      }
    }
  }

  test("gives the rest of a block before the numbers of the next one to a batch") {
    TestControl.executeEmbed {
      for {
        observed <- observed(step = 10)
        first    <- observed.sequences.nextBatch(LabelNumbers, 8)(using SequenceScope.global)
        second   <- observed.sequences.nextBatch(LabelNumbers, 4)(using SequenceScope.global)
      } yield assertEquals((first.toList, second.toList), ((1L to 8L).toList, (9L to 12L).toList))
    }
  }

  test("raises the counter again after a conflict, up to the attempts of the cluster") {
    TestControl.executeEmbed {
      for {
        passing <- observed(step = 1, conflicts = 2)
        number  <- passing.sequences.next(ParcelNumbers)(using SequenceScope.tenant("north"))
        failing <- observed(step = 1, conflicts = 3)
        failed  <- failing.sequences.next(ParcelNumbers)(using SequenceScope.tenant("north")).attempt
        after   <- failing.sequences.next(ParcelNumbers)(using SequenceScope.tenant("north"))
      } yield {
        assertEquals((number, after), (1L, 1L))
        assertEquals(passing.counted("coilix_elasticsearch_retries_total"), 2L)
        assert(failed.left.exists(_.isInstanceOf[ElasticsearchException]), failed.toString)
      }
    }
  }

  test("fails without a request when the scope lacks the tenant or the batch is empty") {
    for {
      observed <- observed(step = 1)
      unscoped <- observed.sequences.next(ParcelNumbers)(using SequenceScope.global).attempt
      empty    <- observed.sequences.nextBatch(LabelNumbers, 0)(using SequenceScope.global).attempt
      sent     <- observed.http.requests.get
    } yield {
      assert(List(unscoped, empty).forall(_.left.exists(_.isInstanceOf[IllegalArgumentException])), s"$unscoped, $empty")
      assertEquals(sent, Nil)
    }
  }
}
