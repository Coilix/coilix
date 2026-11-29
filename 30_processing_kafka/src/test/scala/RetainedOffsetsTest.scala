package dev.coilix.processing.kafka

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.kafka.KafkaAdmin
import dev.coilix.kafka.KafkaClient
import dev.coilix.kafka.KafkaClientSettings
import dev.coilix.kafka.KafkaClients
import dev.coilix.kafka.KafkaSettings
import dev.coilix.kafka.KafkaTopic
import dev.coilix.kafka.TopicSettings
import java.util.UUID
import munit.CatsEffectSuite
import org.apache.kafka.clients.admin.RecordsToDelete
import org.apache.kafka.common.TopicPartition
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

final class RetainedOffsetsTest extends CatsEffectSuite {

  override def munitIOTimeout: scala.concurrent.duration.Duration = 90.seconds

  private val broker = ResourceSuiteLocalFixture("kafka", EmbeddedBroker.resource)

  override def munitFixtures: Seq[munit.AnyFixture[?]] = List(broker)

  private val group = "pallet-loading"

  private def kafka: Resource[IO, KafkaClient] =
    KafkaClients
      .resource(KafkaSettings(Map(KafkaClients.Default -> KafkaClientSettings(bootstrapServers = broker()))))
      .map(_.client(KafkaClients.Default))

  private def pallets(kafka: KafkaClient, records: Int): IO[TopicPartition] = {
    val topic = KafkaTopic[String, String](s"pallets-${UUID.randomUUID()}", settings = TopicSettings(partitions = 1))
    kafka.admin.createTopics(List(topic)) *>
      kafka.publishAll(topic, (1 to records).toList.map(i => s"key-$i" -> s"pallet-$i")).as(TopicPartition(topic.name, 0))
  }

  private def removedBefore(admin: KafkaAdmin, partition: TopicPartition, offset: Long): IO[Unit] = {
    val removal = admin.admin.deleteRecords(Map(partition -> RecordsToDelete.beforeOffset(offset)).asJava).all()
    IO.fromCompletableFuture(IO(removal.toCompletionStage.toCompletableFuture)).void
  }

  test("moves only the committed offsets that the retention removed to the oldest kept record") {
    kafka.use { kafka =>
      for {
        removed <- pallets(kafka, records = 10)
        ahead   <- pallets(kafka, records = 10)
        unread  <- pallets(kafka, records = 10)
        _       <- kafka.admin.alterOffsets(group, Map(removed -> 2L, ahead -> 7L))
        _       <- removedBefore(kafka.admin, removed, 6L) *> removedBefore(kafka.admin, ahead, 4L)
        drifted <- RetainedOffsets(kafka.admin, group).drifted(Set(removed, ahead, unread))
      } yield assertEquals(drifted, Map(removed -> 6L))
    }
  }

  test("finds nothing to move for a group without committed offsets") {
    kafka.use { kafka =>
      for {
        unread  <- pallets(kafka, records = 3)
        drifted <- RetainedOffsets(kafka.admin, "new-group").drifted(Set(unread))
      } yield assertEquals(drifted, Map.empty)
    }
  }
}
