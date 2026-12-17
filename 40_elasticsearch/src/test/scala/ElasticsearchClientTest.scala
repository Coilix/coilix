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
import dev.coilix.config.valuetype.Secret
import dev.coilix.elasticsearch.shipping.Depot
import dev.coilix.entity.AccessHierarchy
import dev.coilix.entity.Change
import dev.coilix.entity.ChangeKind
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityActor
import dev.coilix.entity.EntityChangeListener
import dev.coilix.metrics.OpenTelemetryMetrics
import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

final class ElasticsearchClientTest extends CatsEffectSuite {

  /** Answers with the statuses in turn, the last one for good, and keeps the requests it got. */
  private case class Scripted(
    statuses: Ref[IO, List[Int]],
    requests: Ref[IO, List[ElasticRequest]],
    running:  Ref[IO, (Int, Int)]
  ) extends HttpClient[IO] {

    /** The most requests that were sent at the same time. */
    def mostAtOnce: IO[Int] = running.get.map(_._2)

    override def send(request: ElasticRequest): IO[HttpResponse] =
      requests.update(_ :+ request) *> running.update((now, most) => (now + 1, most.max(now + 1))) *> IO.sleep(1.second) *>
        running.update((now, most) => (now - 1, most)) *> statuses.modify {
          case status :: Nil  => (List(status), status)
          case status :: rest => (rest, status)
          case Nil            => (Nil, 200)
        }.map(status => HttpResponse(status, Some(HttpEntity.StringEntity("""{"acknowledged": true}""", None)), Map.empty))

    override def close(): IO[Unit] = IO.unit
  }

  private case class Observed(client: ElasticsearchClient, http: Scripted, reader: InMemoryMetricReader) {

    def counted(name: String, attribute: String, value: String): Long =
      reader.collectAllMetrics().asScala.filter(_.getName == name).flatMap(_.getLongSumData.getPoints.asScala)
        .filter(_.getAttributes.get(AttributeKey.stringKey(attribute)) == value).map(_.getValue).sum
  }

  private def observed(
    statuses: List[Int],
    settings: ElasticsearchClusterSettings = ElasticsearchClusterSettings(List("http://es:9200"))
  )
    : IO[Observed] = {
    val reader   = InMemoryMetricReader.create()
    val provider = SdkMeterProvider.builder().registerMetricReader(reader).build()
    for {
      metrics <- ElasticsearchMetrics(OpenTelemetryMetrics(provider.get(OpenTelemetryMetrics.meterName)))
      http    <- (Ref.of[IO, List[Int]](statuses), Ref.of[IO, List[ElasticRequest]](Nil), Ref.of[IO, (Int, Int)]((0, 0)))
                   .mapN(Scripted.apply)
      reads   <- Semaphore[IO](settings.concurrency.reads.toLong)
      writes  <- Semaphore[IO](settings.concurrency.writes.toLong)
    } yield Observed(ElasticsearchClient("default", settings, http, reads, writes, metrics), http, reader)
  }

  private val health = RestRequest("GET", "/_cluster/health")

  test("sends a request rejected as busy again until it succeeds, counting the attempts and the retries") {
    TestControl.executeEmbed {
      for {
        observed <- observed(List(429, 503, 200))
        response <- observed.client.read(RequestLabels.raw("health"))(health)
        sent     <- observed.http.requests.get
      } yield {
        assertEquals((response.status, sent.size), (200, 3))
        assertEquals(observed.counted("coilix_elasticsearch_retries_total", "reason", "rejected"), 1L)
        assertEquals(observed.counted("coilix_elasticsearch_retries_total", "reason", "unavailable"), 1L)
        assertEquals(observed.counted("coilix_elasticsearch_requests_total", "outcome", "rejected"), 2L)
        assertEquals(observed.counted("coilix_elasticsearch_requests_total", "outcome", "success"), 1L)
      }
    }
  }

  test("gives up after the most attempts and returns the last busy response") {
    val settings = ElasticsearchClusterSettings(List("http://es:9200"), retry = ElasticsearchRetrySettings(maxAttempts = 3))
    TestControl.executeEmbed {
      for {
        observed <- observed(List(429), settings)
        response <- observed.client.write(RequestLabels.raw("health"))(health)
        sent     <- observed.http.requests.get
      } yield assertEquals((response.status, sent.size), (429, 3))
    }
  }

  test("does not send again a request that failed for another reason") {
    TestControl.executeEmbed {
      for {
        observed <- observed(List(400))
        response <- observed.client.read(RequestLabels.raw("health"))(health)
        sent     <- observed.http.requests.get
        failed   <- observed.client.successful(health)(response).attempt
      } yield {
        assertEquals((response.status, sent.size), (400, 1))
        assert(failed.left.exists(_.isInstanceOf[ElasticsearchException]))
      }
    }
  }

  test("sends the credentials of the cluster, an API key before a user and password") {
    val withKey  = ElasticsearchClusterSettings(
      List("http://es:9200"),
      auth = ElasticsearchAuthSettings(username = Some("elastic"), password = Some(Secret("s3cret")), apiKey = Some(Secret("key")))
    )
    val withUser = withKey.copy(auth = withKey.auth.copy(apiKey = None))
    TestControl.executeEmbed(for {
      keyed  <- observed(List(200), withKey)
      _      <- keyed.client.read(RequestLabels.raw("health"))(health)
      user   <- observed(List(200), withUser)
      _      <- user.client.read(RequestLabels.raw("health"))(health)
      byKey  <- keyed.http.requests.get
      byUser <- user.http.requests.get
    } yield {
      assertEquals(byKey.flatMap(_.headers.get("Authorization")), List("ApiKey key"))
      assertEquals(byUser.flatMap(_.headers.get("Authorization")), List("Basic ZWxhc3RpYzpzM2NyZXQ="))
    })
  }

  test("lets as many requests of a kind run at the same time as the cluster allows") {
    val settings = ElasticsearchClusterSettings(List("http://es:9200"), concurrency = ElasticsearchConcurrencySettings(reads = 2))
    TestControl.executeEmbed {
      for {
        observed <- observed(List(200), settings)
        _        <- List.fill(5)(observed.client.read(RequestLabels.raw("health"))(health)).parSequence_
        most     <- observed.http.mostAtOnce
      } yield assertEquals(most, 2)
    }
  }

  test("logs and counts a failing listener under its name and keeps the change") {
    val failing = new EntityChangeListener {
      override def name: String = "audit"

      override def onChange[E <: Entity](change: Change[E]): IO[Unit] = IO.raiseError(RuntimeException("down"))
    }
    TestControl.executeEmbed(for {
      observed <- observed(List(200))
      context   = RepositoryContext(observed.client, AccessHierarchy.flat, EntityActor.none, List(failing))
      change    = Change(Depot, ChangeKind.Created, None, None)
      result   <- context.published(change)
    } yield {
      assertEquals(result, change)
      assertEquals(observed.counted("coilix_entity_change_listener_failures_total", "listener", "audit"), 1L)
    })
  }
}
