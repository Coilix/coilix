package dev.coilix.kafka

import cats.effect.IO
import cats.effect.Resource
import io.github.embeddedkafka.EmbeddedKafka
import io.github.embeddedkafka.EmbeddedKafkaConfig
import java.util.UUID
import java.util.concurrent.CompletableFuture
import org.apache.kafka.clients.admin.RecordsToDelete
import org.apache.kafka.common.TopicPartition
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/** A Kafka broker inside the test JVM on free ports, and helpers for the tests that use it. */
object KafkaBroker {

  /** Starts a broker and gives its bootstrap servers; the broker stops with the resource. */
  def resource: Resource[IO, String] =
    Resource
      .make(IO.blocking(EmbeddedKafka.start()(using EmbeddedKafkaConfig(kafkaPort = 0, zooKeeperPort = 0))))(broker =>
        IO.blocking(broker.stop(true))
      )
      .map(broker => s"localhost:${broker.config.kafkaPort}")

  /** A topic name no other test uses. */
  def uniqueName(prefix: String): String = s"$prefix-${UUID.randomUUID()}"

  /**
   * Removes the records of the partition before the offset, as the retention of the topic would, once the broker shows them,
   * because the latest offset of the broker can lag behind the confirmed records for a moment.
   */
  def removeBefore(admin: KafkaAdmin, partition: TopicPartition, offset: Long): IO[Unit] =
    admin
      .latestOffsets(Set(partition))
      .map(_.getOrElse(partition, 0L) >= offset)
      .ifM(
        IO.fromCompletableFuture(IO(removal(admin, partition, offset))).void,
        IO.sleep(20.millis) *> removeBefore(admin, partition, offset)
      )

  private def removal(admin: KafkaAdmin, partition: TopicPartition, offset: Long): CompletableFuture[Void] =
    admin.admin.deleteRecords(Map(partition ->
      RecordsToDelete.beforeOffset(offset)).asJava).all().toCompletionStage.toCompletableFuture

  /** The settings of clients named `names`, all connected to the broker. */
  def settings(servers: String, names: String*): KafkaSettings =
    KafkaSettings(names.map(name => name -> KafkaClientSettings(bootstrapServers = servers)).toMap)
}
