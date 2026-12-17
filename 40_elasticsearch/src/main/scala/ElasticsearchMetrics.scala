package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.metrics.MetricCounter
import dev.coilix.metrics.MetricGauge
import dev.coilix.metrics.MetricHistogram
import dev.coilix.metrics.Metrics
import dev.coilix.metrics.OpenTelemetryMetrics
import io.opentelemetry.api.OpenTelemetry
import scala.concurrent.duration.FiniteDuration

/**
 * The metrics of the Elasticsearch clusters:
 *
 *   - `coilix_elasticsearch_requests_total` (`cluster`, `entity`, `operation`, `outcome` `success`, `not_found`, `conflict`,
 *     `rejected` or `error`) and `coilix_elasticsearch_request_duration_seconds` (`cluster`, `entity`, `operation`), every
 *     attempt of a request;
 *   - `coilix_elasticsearch_bulk_items_total` (`cluster`, `entity`, `outcome`), the documents of bulk writes;
 *   - `coilix_elasticsearch_retries_total` (`cluster`, `entity`, `reason` `rejected`, `unavailable` or `conflict`), requests
 *     sent again and changes read again;
 *   - `coilix_elasticsearch_permit_wait_seconds` and `coilix_elasticsearch_permits_in_use` (`cluster`, `kind` `read` or
 *     `write`), the waits for a free place and the places taken;
 *   - `coilix_sequence_values_total` and `coilix_sequence_block_refills_total` (`cluster`, `sequence`), the numbers given out
 *     and the blocks taken from the store;
 *   - `coilix_entity_change_listener_failures_total` (`entity`, `listener`), failures of listeners of changes.
 *
 * Requests outside repositories have the entity `none`.
 */
case class ElasticsearchMetrics(
  requests:         MetricCounter,
  durations:        MetricHistogram,
  bulkItems:        MetricCounter,
  retries:          MetricCounter,
  permitWaits:      MetricHistogram,
  permitsInUse:     MetricGauge,
  sequenceValues:   MetricCounter,
  sequenceRefills:  MetricCounter,
  listenerFailures: MetricCounter,
  taken:            Ref[IO, Map[(String, RequestKind), Int]]
) {

  /** Records an attempt of a request. */
  def requested(cluster: String, labels: RequestLabels, outcome: String, took: FiniteDuration): IO[Unit] =
    requests.increment("cluster" -> cluster, "entity" -> labels.entity, "operation" -> labels.operation, "outcome" -> outcome) *>
      durations.recordDuration(took, "cluster" -> cluster, "entity" -> labels.entity, "operation" -> labels.operation)

  /** Records a document of a bulk write. */
  def bulkItem(cluster: String, entity: String, outcome: String): IO[Unit] =
    bulkItems.increment("cluster" -> cluster, "entity" -> entity, "outcome" -> outcome)

  /** Records a request sent again or a change read again. */
  def retried(cluster: String, labels: RequestLabels, reason: String): IO[Unit] =
    retries.increment("cluster" -> cluster, "entity" -> labels.entity, "reason" -> reason)

  /** Records the wait for a free place. */
  def waited(cluster: String, kind: RequestKind, took: FiniteDuration): IO[Unit] =
    permitWaits.recordDuration(took, "cluster" -> cluster, "kind" -> kind.label)

  /** Runs `action` counted among the places taken. */
  def inUse[A](cluster: String, kind: RequestKind)(action: IO[A]): IO[A] =
    IO.uncancelable(poll => change(cluster, kind, 1) *> poll(action).guarantee(change(cluster, kind, -1)))

  /** Records `count` numbers given out and, when `refilled`, a block taken from the store. */
  def sequence(cluster: String, name: String, count: Int, refilled: Boolean): IO[Unit] =
    sequenceValues.add(count.toLong, "cluster" -> cluster, "sequence" -> name) *>
      IO.whenA(refilled)(sequenceRefills.increment("cluster" -> cluster, "sequence" -> name))

  /** Records a failure of a listener of changes. */
  def listenerFailed(entity: String, listener: String): IO[Unit] =
    listenerFailures.increment("entity" -> entity, "listener" -> listener)

  private def change(cluster: String, kind: RequestKind, by: Int): IO[Unit] =
    taken
      .updateAndGet(counts => counts.updated((cluster, kind), counts.getOrElse((cluster, kind), 0) + by))
      .flatMap(counts =>
        permitsInUse.set(counts.getOrElse((cluster, kind), 0).toDouble, "cluster" -> cluster, "kind" -> kind.label)
      )
}

/** The instruments on a [[dev.coilix.metrics.Metrics]]. */
object ElasticsearchMetrics {

  /** The instruments on `metrics`. */
  def apply(metrics: Metrics): IO[ElasticsearchMetrics] =
    Ref.of[IO, Map[(String, RequestKind), Int]](Map.empty).map { taken =>
      ElasticsearchMetrics(
        metrics.counter("coilix_elasticsearch_requests_total", "Attempts of requests to Elasticsearch"),
        metrics.histogram("coilix_elasticsearch_request_duration_seconds", "Durations of requests to Elasticsearch", "s"),
        metrics.counter("coilix_elasticsearch_bulk_items_total", "Documents of bulk writes to Elasticsearch"),
        metrics.counter("coilix_elasticsearch_retries_total", "Requests to Elasticsearch sent again and changes read again"),
        metrics.histogram("coilix_elasticsearch_permit_wait_seconds", "Waits for a free place of a cluster", "s"),
        metrics.gauge("coilix_elasticsearch_permits_in_use", "Places of a cluster taken by requests"),
        metrics.counter("coilix_sequence_values_total", "Numbers of sequences given out"),
        metrics.counter("coilix_sequence_block_refills_total", "Blocks of numbers of sequences taken from the store"),
        metrics.counter("coilix_entity_change_listener_failures_total", "Failures of listeners of changes of entities"),
        taken
      )
    }

  /** Instruments that record nothing. */
  val none: IO[ElasticsearchMetrics] =
    apply(OpenTelemetryMetrics(OpenTelemetry.noop().getMeter(OpenTelemetryMetrics.meterName)))
}
