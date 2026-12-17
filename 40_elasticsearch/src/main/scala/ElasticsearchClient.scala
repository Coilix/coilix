package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.std.Semaphore
import com.sksamuel.elastic4s.ElasticClient
import com.sksamuel.elastic4s.ElasticNodeEndpoint
import com.sksamuel.elastic4s.ElasticRequest
import com.sksamuel.elastic4s.HttpClient
import com.sksamuel.elastic4s.HttpEntity
import com.sksamuel.elastic4s.HttpResponse
import com.sksamuel.elastic4s.http4s.Http4sClient
import dev.coilix.common.ResourceIO
import io.circe.Json
import io.circe.parser.parse
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.Base64
import org.http4s.ember.client.EmberClientBuilder
import scala.concurrent.duration.DurationLong
import scala.concurrent.duration.FiniteDuration

/**
 * The client of one Elasticsearch cluster. Every request waits for a free place of its kind, reads or writes, is sent again
 * when the cluster rejects it as busy, with the status 429 or 503, and is recorded in the metrics.
 *
 * ```scala
 * client.read(RequestLabels.raw("health"))(RestRequest("GET", "/_cluster/health"))
 * ```
 *
 * [[dev.coilix.elasticsearch.ElasticsearchClient.elastic]] is the client of elastic4s on the same connections, for typed
 * requests such as aggregations; its requests bypass the places, retries and metrics.
 */
case class ElasticsearchClient(
  name:     String,
  settings: ElasticsearchClusterSettings,
  http:     HttpClient[IO],
  reads:    Semaphore[IO],
  writes:   Semaphore[IO],
  metrics:  ElasticsearchMetrics
) {

  /**
   * The client of elastic4s, which sends its requests with the credentials of the cluster given in its options. It is made
   * once, on first use; closing it is left to the connections of this client.
   */
  lazy val elastic: ElasticClient[IO] = ElasticClient(http)

  /** Sends a request that only reads. */
  def read(labels: RequestLabels)(request: RestRequest): IO[RestResponse] =
    send(RequestKind.Read, labels, request)

  /** Sends a request that writes. */
  def write(labels: RequestLabels)(request: RestRequest): IO[RestResponse] =
    send(RequestKind.Write, labels, request)

  /** The name of an index of the application in this cluster, with its prefix. */
  def indexName(name: String): String = settings.indexName(name)

  /** Fails with an [[dev.coilix.elasticsearch.ElasticsearchException]] unless the response is successful. */
  def successful(request: RestRequest)(response: RestResponse): IO[RestResponse] =
    if (response.successful) {
      IO.pure(response)
    } else {
      IO.raiseError(ElasticsearchException(name, s"${request.method} ${request.path}", response.status, response.errorReason))
    }

  private def send(kind: RequestKind, labels: RequestLabels, request: RestRequest): IO[RestResponse] =
    guarded(kind)(attempt(labels, request, 1))

  private def guarded[A](kind: RequestKind)(action: IO[A]): IO[A] = {
    val places = kind match {
      case RequestKind.Read  => reads
      case RequestKind.Write => writes
    }
    IO.monotonic.flatMap { start =>
      places.permit.surround(
        IO.monotonic.flatMap(now => metrics.waited(name, kind, now - start)) *> metrics.inUse(name, kind)(action)
      )
    }
  }

  private def attempt(labels: RequestLabels, request: RestRequest, number: Int): IO[RestResponse] =
    http.send(ElasticsearchClient.elasticRequest(request, settings.auth)).timeout(settings.requestTimeout).timed.flatMap {
      (took, raw) => recorded(labels, request, number, took, ElasticsearchClient.responseOf(raw))
    }

  private def recorded(labels: RequestLabels, request: RestRequest, number: Int, took: FiniteDuration, response: RestResponse)
    : IO[RestResponse] =
    metrics.requested(name, labels, response.outcome, took) *> retried(labels, request, number, response)

  private def retried(labels: RequestLabels, request: RestRequest, number: Int, response: RestResponse): IO[RestResponse] =
    if (response.busy && number < settings.retry.maxAttempts) {
      metrics.retried(name, labels, if (response.status == 429) "rejected" else "unavailable") *>
        backoff(number).flatMap(IO.sleep) *> attempt(labels, request, number + 1)
    } else {
      IO.pure(response)
    }

  private def backoff(number: Int): IO[FiniteDuration] =
    IO.realTime.map { now =>
      val doubled = settings.retry.initialDelay.toMillis * (1L << math.min(number - 1, 20))
      val capped  = math.min(doubled, settings.retry.maxDelay.toMillis)
      (capped / 2 + (capped / 2) * (now.toNanos % 1000) / 1000).millis
    }
}

/** Opening of clients. */
object ElasticsearchClient {

  /** A client of the cluster `name`, whose connections close with the resource. */
  def resource(
    name:     String,
    settings: ElasticsearchClusterSettings,
    metrics:  ElasticsearchMetrics
  ): ResourceIO[ElasticsearchClient] =
    EmberClientBuilder
      .default[IO]
      .withMaxTotal(settings.connections.maxTotal)
      .withMaxPerKey(_ => settings.connections.maxPerNode)
      .withIdleConnectionTime(settings.connections.idleTimeout)
      .withTimeout(settings.requestTimeout)
      .build
      .evalMap(http => opened(name, settings, metrics, http))

  private def opened(
    name:     String,
    settings: ElasticsearchClusterSettings,
    metrics:  ElasticsearchMetrics,
    http:     org.http4s.client.Client[IO]
  ): IO[ElasticsearchClient] =
    for {
      nodes  <- IO(settings.uris.map(uri => Http4sClient[IO](http, endpointOf(uri))).toVector)
      client <- RoundRobinHttpClient.of(nodes)
      reads  <- Semaphore[IO](settings.concurrency.reads.toLong)
      writes <- Semaphore[IO](settings.concurrency.writes.toLong)
    } yield ElasticsearchClient(name, settings, client, reads, writes, metrics)

  private def endpointOf(uri: String): ElasticNodeEndpoint = {
    val parsed = URI.create(uri)
    val port   = Option(parsed.getPort).filter(_ > 0).getOrElse(if (parsed.getScheme == "https") 443 else 9200)
    ElasticNodeEndpoint(parsed.getScheme, parsed.getHost, port, Option(parsed.getPath).filter(_.nonEmpty))
  }

  private def elasticRequest(request: RestRequest, auth: ElasticsearchAuthSettings): ElasticRequest =
    ElasticRequest(
      method   = request.method,
      endpoint = request.path,
      params   = request.parameters,
      entity   = request.body.map(_.rendered).map((content, contentType) => HttpEntity(content, contentType)),
      headers  = authorization(auth).map("Authorization" -> _).toMap
    )

  private def authorization(auth: ElasticsearchAuthSettings): Option[String] =
    auth.apiKey
      .map(key => s"ApiKey ${key.value}")
      .orElse(auth.username.zip(auth.password).map((user, secret) => s"Basic ${basic(s"$user:${secret.value}")}"))

  private def basic(credentials: String): String =
    Base64.getEncoder.encodeToString(credentials.getBytes(StandardCharsets.UTF_8))

  private def responseOf(raw: HttpResponse): RestResponse =
    RestResponse(raw.statusCode, raw.entity.map(_.content).filter(_.nonEmpty).flatMap(parse(_).toOption).getOrElse(Json.Null))
}
