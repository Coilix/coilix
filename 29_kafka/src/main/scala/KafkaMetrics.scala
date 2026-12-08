package dev.coilix.kafka

import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.common.ResourceIO
import dev.coilix.metrics.OpenTelemetryMetrics
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.metrics.Meter
import io.opentelemetry.api.metrics.ObservableDoubleMeasurement
import io.opentelemetry.api.metrics.ObservableLongMeasurement
import java.util.function.Consumer

/**
 * Chosen metrics of the Kafka clients, read from their [[dev.coilix.kafka.KafkaMetricsRegistry]] when the metrics are
 * collected:
 *
 *   - `coilix_kafka_consumer_lag` (`client`, `group`, `topic`, `partition`), the records of a partition not read yet,
 *   - `coilix_kafka_consumer_records_total` (`client`, `group`, `topic`), the records read,
 *   - `coilix_kafka_producer_records_total`, `coilix_kafka_producer_errors_total` and `coilix_kafka_producer_retries_total`
 *     (`client`, `topic`), the records sent, those that failed and the retries,
 *   - `coilix_kafka_request_latency_seconds` (`client`, `kind` `producer` or `consumer`), the average time of a request.
 *
 * Values of clients with the same tags, such as two consumers of one group, are added up; latencies are averaged. The
 * consumers name a topic as Kafka reports it in their metrics, with each `.` replaced by `_`.
 *
 * @param instruments
 *   the observed instruments, closed with the resource
 */
case class KafkaMetrics(instruments: List[AutoCloseable])

/** Observes the Kafka clients. */
object KafkaMetrics {

  /** The name of the gauge of the lag. */
  val lag: String = "coilix_kafka_consumer_lag"

  /** The name of the counter of read records. */
  val consumerRecords: String = "coilix_kafka_consumer_records_total"

  /** The name of the counter of sent records. */
  val producerRecords: String = "coilix_kafka_producer_records_total"

  /** The name of the counter of records that failed to be sent. */
  val producerErrors: String = "coilix_kafka_producer_errors_total"

  /** The name of the counter of retried sends. */
  val producerRetries: String = "coilix_kafka_producer_retries_total"

  /** The name of the gauge of the request latency. */
  val requestLatency: String = "coilix_kafka_request_latency_seconds"

  private val fetchGroup    = "consumer-fetch-manager-metrics"
  private val topicGroup    = "producer-topic-metrics"
  private val producerGroup = "producer-metrics"

  /** Metrics on `meter` of the clients in `registry`, observed while the resource is open. */
  def observing(meter: Meter, registry: KafkaMetricsRegistry): ResourceIO[KafkaMetrics] =
    List(
      instrument(
        IO(
          meter
            .gaugeBuilder(lag)
            .setDescription("Records of a partition that the consumer has not read yet")
            .buildWithCallback(summed(registry, fetchGroup, "records-lag", List("topic", "partition")))
        )
      ),
      counter(meter, registry, consumerRecords, "Records read by the consumers", fetchGroup, "records-consumed-total"),
      counter(meter, registry, producerRecords, "Records sent by the producers", topicGroup, "record-send-total"),
      counter(meter, registry, producerErrors, "Records that the producers failed to send", topicGroup, "record-error-total"),
      counter(meter, registry, producerRetries, "Sends of records that the producers retried", topicGroup, "record-retry-total"),
      instrument(
        IO(
          meter
            .gaugeBuilder(requestLatency)
            .setDescription("The average time of a request of the clients")
            .setUnit("s")
            .buildWithCallback(latencies(registry))
        )
      )
    ).sequence.map(KafkaMetrics(_))

  private def counter(
    meter:       Meter,
    registry:    KafkaMetricsRegistry,
    name:        String,
    description: String,
    group:       String,
    metric:      String
  ): ResourceIO[AutoCloseable] =
    instrument(IO(meter.counterBuilder(name).setDescription(description).buildWithCallback(counted(registry, group, metric))))

  private def instrument(created: IO[AutoCloseable]): ResourceIO[AutoCloseable] =
    Resource.make(created)(instrument => IO(instrument.close()))

  private def summed(
    registry: KafkaMetricsRegistry,
    group:    String,
    metric:   String,
    tags:     List[String]
  ): Consumer[ObservableDoubleMeasurement] =
    measurement =>
      grouped(registry, group, metric, tags).foreach((attributes, values) => measurement.record(values.sum, attributes))

  private def counted(registry: KafkaMetricsRegistry, group: String, metric: String): Consumer[ObservableLongMeasurement] =
    measurement =>
      grouped(registry, group, metric, List("topic")).foreach((attributes, values) =>
        measurement.record(values.sum.toLong, attributes)
      )

  private def grouped(
    registry: KafkaMetricsRegistry,
    group:    String,
    metric:   String,
    tags:     List[String]
  ): Map[Attributes, List[Double]] =
    registry.current
      .filter(value => value.group == group && value.name == metric && tags.forall(value.tags.contains))
      .groupMap(value =>
        OpenTelemetryMetrics.attributes(
          List("client" -> value.client) ++ value.consumerGroup.map("group" -> _) ++ tags.map(tag => tag -> value.tags(tag))
        )
      )(_.value)

  private def latencies(registry: KafkaMetricsRegistry): Consumer[ObservableDoubleMeasurement] =
    measurement =>
      registry.current
        .collect {
          case value if value.group == producerGroup && value.name == "request-latency-avg" =>
            (value.client, "producer", value.value)
          case value if value.group == fetchGroup && value.name == "fetch-latency-avg"      => (value.client, "consumer", value.value)
        }
        .groupMap((client, kind, _) => OpenTelemetryMetrics.attributes(List("client" -> client, "kind" -> kind)))(_._3)
        .foreach((attributes, millis) => measurement.record(millis.sum / millis.size / 1000, attributes))
}
