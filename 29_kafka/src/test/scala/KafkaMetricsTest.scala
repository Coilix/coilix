package dev.coilix.kafka

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.metrics.OpenTelemetryMetrics
import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.metrics.data.MetricData
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

class KafkaMetricsTest extends CatsEffectSuite {

  override def munitIOTimeout: scala.concurrent.duration.Duration = 90.seconds

  private val broker = ResourceSuiteLocalFixture("kafka", KafkaBroker.resource)

  override def munitFixtures: Seq[munit.AnyFixture[?]] = List(broker)

  private case class Observed(reader: InMemoryMetricReader, registry: KafkaMetricsRegistry, kafka: KafkaClient) {

    def collected: Map[String, MetricData] = reader.collectAllMetrics().asScala.map(data => data.getName -> data).toMap

    def counted(name: String, topic: String): Long =
      collected.get(name).toList.flatMap(_.getLongSumData.getPoints.asScala).filter(point =>
        point.getAttributes.get(AttributeKey.stringKey("topic")) == topic &&
          point.getAttributes.get(AttributeKey.stringKey("client")) == KafkaClients.Default
      ).map(_.getValue).sum
  }

  private def observed: Resource[IO, Observed] = {
    val reader   = InMemoryMetricReader.create()
    val provider = SdkMeterProvider.builder().registerMetricReader(reader).build()
    for {
      registry <- KafkaMetricsRegistry.resource
      _        <- KafkaMetrics.observing(provider.get(OpenTelemetryMetrics.meterName), registry)
      kafka    <- KafkaClient.resource(KafkaClients.Default, KafkaClientSettings(broker()), Some(registry))
    } yield Observed(reader, registry, kafka)
  }

  private def topic: KafkaTopic[String, String] =
    KafkaTopic(KafkaBroker.uniqueName("invoices"), settings = TopicSettings(partitions = 1))

  test("reports the records sent by the producer and read by a consumer group of each client while it is open") {
    val invoices = topic
    observed.use { seen =>
      for {
        _    <- seen.kafka.admin.createTopics(List(invoices))
        _    <- seen.kafka.publishAll(invoices, List("a" -> "first", "b" -> "second", "c" -> "third"))
        read <- seen.kafka.subscribe(invoices, "billing").take(3).drop(2).evalMap(_ =>
                  IO(seen.counted(KafkaMetrics.consumerRecords, invoices.name))
                ).compile.lastOrError
      } yield {
        assertEquals(read, 3L)
        assertEquals(seen.counted(KafkaMetrics.consumerRecords, invoices.name), 0L)
        assertEquals(seen.counted(KafkaMetrics.producerRecords, invoices.name), 3L)
        assertEquals(seen.counted(KafkaMetrics.producerErrors, invoices.name), 0L)
        assert(seen.collected.contains(KafkaMetrics.requestLatency), seen.collected.keySet.toString)
      }
    }
  }

  test("tags the lag with the client, the group, the topic and the partition") {
    val invoices = topic
    observed.use { seen =>
      for {
        _   <- seen.kafka.admin.createTopics(List(invoices))
        _   <- seen.kafka.publishAll(invoices, List("a" -> "first", "b" -> "second"))
        lag <- seen.kafka.subscribe(invoices, "audit").take(1).evalMap(_ => IO(lagTags(seen))).compile.lastOrError
      } yield assertEquals(lag, Set(List(KafkaClients.Default, "audit", invoices.name, "0")))
    }
  }

  test("forgets the metrics of a client after it closes") {
    KafkaMetricsRegistry.resource.use { registry =>
      KafkaClient.resource(KafkaClients.Default, KafkaClientSettings(broker()), Some(registry)).use(_ =>
        IO(assert(registry.current.nonEmpty))
      ) *> registry.snapshot.map(values => assertEquals(values, Nil))
    }
  }

  test("leaves the reporters of the settings in metric.reporters") {
    val properties = Map("metric.reporters" -> "com.example.Reporter")
    KafkaMetricsRegistry.resource.use(registry =>
      IO(assertEquals(
        KafkaMetricsReporter.connected(properties, registry, "backup").get("metric.reporters"),
        Some(s"com.example.Reporter,${classOf[KafkaMetricsReporter].getName}")
      ))
    )
  }

  private def lagTags(seen: Observed): Set[List[String]] =
    seen.collected.get(KafkaMetrics.lag).toList.flatMap(_.getDoubleGaugeData.getPoints.asScala).map(point =>
      List("client", "group", "topic", "partition").map(key => point.getAttributes.get(AttributeKey.stringKey(key)))
    ).toSet
}
