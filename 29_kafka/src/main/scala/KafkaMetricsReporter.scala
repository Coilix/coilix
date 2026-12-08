package dev.coilix.kafka

import java.util.List as JavaList
import java.util.Map as JavaMap
import java.util.concurrent.atomic.AtomicReference
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.common.MetricName
import org.apache.kafka.common.metrics.KafkaMetric
import org.apache.kafka.common.metrics.MetricsReporter
import scala.jdk.CollectionConverters.*

/**
 * Keeps the metrics of one Kafka client for a [[dev.coilix.kafka.KafkaMetricsRegistry]]. Kafka creates the reporter from
 * `metric.reporters` with its constructor without parameters and tells it about metrics on its own threads, so the reporter
 * finds its registry by the id in [[dev.coilix.kafka.KafkaMetricsReporter.registryKey]] and keeps the metrics in an
 * `AtomicReference`.
 */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
final class KafkaMetricsReporter extends MetricsReporter {

  private val metrics = AtomicReference(Map.empty[MetricName, KafkaMetric])

  private val owner = AtomicReference(Option.empty[(KafkaMetricsRegistry, String, Option[String])])

  override def configure(configs: JavaMap[String, ?]): Unit = {
    val setting = (key: String) => Option(configs.get(key)).map(_.toString)
    setting(KafkaMetricsReporter.registryKey).flatMap(KafkaMetricsRegistry.find).foreach { registry =>
      owner.set(
        Some((registry, setting(KafkaMetricsReporter.clientKey).getOrElse(""), setting(ConsumerConfig.GROUP_ID_CONFIG)))
      )
      registry.add(this)
    }
  }

  override def init(initial: JavaList[KafkaMetric]): Unit =
    initial.asScala.foreach(metricChange)

  override def metricChange(metric: KafkaMetric): Unit = {
    metrics.updateAndGet(_.updated(metric.metricName, metric))
    ()
  }

  override def metricRemoval(metric: KafkaMetric): Unit = {
    metrics.updateAndGet(_.removed(metric.metricName))
    ()
  }

  override def close(): Unit =
    owner.get.foreach(_._1.remove(this))

  /** The numeric metrics of the client now. */
  def values: List[KafkaMetricValue] =
    owner.get.toList.flatMap((_, client, consumerGroup) =>
      metrics.get.values.toList.flatMap(metric =>
        KafkaMetricsReporter
          .numeric(metric.metricValue)
          .map(
            KafkaMetricValue(
              client,
              consumerGroup,
              metric.metricName.group,
              metric.metricName.name,
              metric.metricName.tags.asScala.toMap,
              _
            )
          )
      )
    )
}

/** The settings that connect a reporter to its registry. */
object KafkaMetricsReporter {

  /** The setting with the id of the registry. */
  val registryKey: String = "coilix.kafka.metrics.registry"

  /** The setting with the name of the client. */
  val clientKey: String = "coilix.kafka.metrics.client"

  /**
   * `properties` with this reporter added to `metric.reporters`, connected to `registry` for the client `client`.
   */
  def connected(properties: Map[String, String], registry: KafkaMetricsRegistry, client: String): Map[String, String] = {
    val reporters =
      (properties.get(org.apache.kafka.clients.CommonClientConfigs.METRIC_REPORTER_CLASSES_CONFIG).toList ++
        List(classOf[KafkaMetricsReporter].getName)).filter(_.nonEmpty).mkString(",")
    properties                                                                                            ++ Map(
      org.apache.kafka.clients.CommonClientConfigs.METRIC_REPORTER_CLASSES_CONFIG -> reporters,
      registryKey                                                                 -> registry.id,
      clientKey                                                                   -> client
    )
  }

  private def numeric(value: Any): Option[Double] =
    value match {
      case number: java.lang.Number if !number.doubleValue.isNaN && !number.doubleValue.isInfinite => Some(number.doubleValue)
      case _ => None
    }
}
