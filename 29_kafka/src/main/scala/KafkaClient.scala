package dev.coilix.kafka

import cats.data.NonEmptySet
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.common.ResourceIO
import fs2.Pipe
import fs2.Stream
import fs2.kafka.CommittableConsumerRecord
import fs2.kafka.CommittableOffset
import fs2.kafka.ConsumerSettings
import fs2.kafka.Deserializer
import fs2.kafka.KafkaConsumer
import fs2.kafka.KafkaProducer
import fs2.kafka.ProducerRecord
import fs2.kafka.ProducerRecords
import fs2.kafka.ProducerSettings
import fs2.kafka.commitBatchWithin
import org.apache.kafka.clients.producer.RecordMetadata
import org.apache.kafka.common.TopicPartition

/**
 * One Kafka cluster: publishing to its topics, reading them with consumer groups and committing what was read.
 *
 * The client has one producer, shared by every publication, and opens a consumer for each stream. Records are typed by the
 * [[dev.coilix.kafka.TopicCodec]]s of the [[dev.coilix.kafka.KafkaTopic]]. A stream of a consumer group commits nothing by
 * itself: the offsets of processed records go through [[dev.coilix.kafka.KafkaClient.commits]], which gives at least once
 * processing. The commits run while the stream reads, so a stream that should end stops after `commits`, not before it,
 * because ending the reading closes the consumer with the offsets still waiting for their batch:
 *
 * ```scala
 * client
 *   .subscribe(ShopTopics.orders, group = "invoicing")
 *   .evalMap(record => invoices.create(record.record.value).as(record.offset))
 *   .through(client.commits)
 * ```
 *
 * Before a group reads, the client applies `removed-offsets` of its consumer settings: by default a committed offset that
 * the retention of the topic already removed moves to the oldest record still kept (see
 * [[dev.coilix.kafka.KafkaClient.prepareOffsets]]).
 *
 * Clients are created from `coilix.kafka.clients` and found in [[dev.coilix.kafka.KafkaClients]].
 *
 * @param name
 *   the name of the client under `coilix.kafka.clients`
 * @param settings
 *   the settings of the client
 * @param producer
 *   the shared producer of the client
 * @param admin
 *   the admin client of the cluster
 */
@Slf4s
case class KafkaClient(
  name:     String,
  settings: KafkaClientSettings,
  producer: KafkaProducer[IO, Array[Byte], Array[Byte]],
  admin:    KafkaAdmin,
  metrics:  Option[KafkaMetricsRegistry] = None
) {

  /** Publishes one record and waits until the brokers confirm it. */
  def publish[K, V](topic: KafkaTopic[K, V], key: K, value: V): IO[RecordMetadata] =
    publishAll(topic, List(key -> value)).map(_.head)

  /** Publishes the records in their order and waits until the brokers confirm all of them. */
  def publishAll[K, V](topic: KafkaTopic[K, V], records: List[(K, V)]): IO[List[RecordMetadata]] =
    producer.produce(ProducerRecords(records.map(record(topic)))).flatten.map(_.toList.map(_._2))

  /** Publishes every key and value of the stream and emits the confirmation of each, in order. */
  def publishing[K, V](topic: KafkaTopic[K, V]): Pipe[IO, (K, V), RecordMetadata] =
    _.evalMap((key, value) => publish(topic, key, value))

  /**
   * Reads the topic as a member of the consumer group, which shares the partitions among its members.
   *
   * A record that the codecs of the topic cannot decode fails the stream with a [[dev.coilix.kafka.RecordDecodingException]].
   */
  def subscribe[K, V](topic: KafkaTopic[K, V], group: String): Stream[IO, CommittableConsumerRecord[IO, K, V]] =
    Stream.exec(prepareOffsets(topic, group)) ++
      consumerStream(topic, group).evalTap(_.subscribeTo(topic.name)).flatMap(_.records)

  /**
   * Reads the given partitions of the topic, without the balancing of the group, which still keeps the committed offsets.
   * Without partitions the stream is empty.
   */
  def assign[K, V](
    topic:      KafkaTopic[K, V],
    group:      String,
    partitions: Set[Int]
  ): Stream[IO, CommittableConsumerRecord[IO, K, V]] =
    NonEmptySet.fromSet(scala.collection.immutable.SortedSet.from(partitions)).fold(noPartitions(topic, group)) { assigned =>
      Stream.exec(prepareOffsets(topic, group, partitions)) ++
        consumerStream(topic, group).evalTap(_.assign(topic.name, assigned)).flatMap(_.records)
    }

  /**
   * Applies `removed-offsets` of the consumer settings to the committed offsets of the group in every partition of the topic.
   * [[dev.coilix.kafka.KafkaClient.subscribe]] calls it before it joins the group.
   */
  def prepareOffsets(topic: KafkaTopic[?, ?], group: String): IO[Unit] =
    admin.partitionsOf(topic.name).flatMap(partitions => prepareOffsets(topic, group, partitions.map(_.partition)))

  /**
   * Applies `removed-offsets` of the consumer settings to the committed offsets of the group in the given partitions, before
   * the group reads them: with [[dev.coilix.kafka.RemovedOffsets.MoveToOldest]] the offsets that the retention removed move to
   * the oldest record still kept. [[dev.coilix.kafka.KafkaClient.assign]] calls it for its partitions, and a reader built on
   * [[dev.coilix.kafka.KafkaClient.consumer]] calls it before it reads. Moving needs a group without active members, so a
   * failure, such as another member of the group already reading, leaves the offsets with a warning in the log.
   */
  def prepareOffsets(topic: KafkaTopic[?, ?], group: String, partitions: Set[Int]): IO[Unit] =
    settings.consumer.removedOffsets match {
      case RemovedOffsets.MoveToOldest => moveRemovedOffsets(topic, group, partitions)
      case RemovedOffsets.FollowReset  => IO.unit
    }

  /** A consumer of the topic in the group, closed with the resource, for work the streams above do not cover. */
  def consumer[K, V](topic: KafkaTopic[K, V], group: String): ResourceIO[KafkaConsumer[IO, K, V]] =
    KafkaConsumer.resource(consumerSettings(topic, group))

  /** Commits the offsets in batches by the `commit` settings of the client, emitting nothing. */
  def commits: Pipe[IO, CommittableOffset[IO], Unit] =
    commitBatchWithin[IO](settings.commit.maxBatch, settings.commit.maxInterval)

  private def moveRemovedOffsets(topic: KafkaTopic[?, ?], group: String, partitions: Set[Int]): IO[Unit] =
    admin
      .moveRemovedOffsets(group, partitions.map(TopicPartition(topic.name, _)))
      .flatMap(warnIfMoved(topic, group, _))
      .handleErrorWith(failure =>
        logF.warn(s"Group $group kept its offsets in topic ${topic.name} on Kafka client $name: ${failure.getMessage}")
      )

  private def warnIfMoved(topic: KafkaTopic[?, ?], group: String, moved: Map[TopicPartition, Long]): IO[Unit] =
    logF
      .warn(
        List(
          s"The retention of topic ${topic.name} removed the committed offsets of group $group in partitions",
          s"${moved.keys.map(_.partition).toList.sorted.mkString(", ")}; the group starts them at the oldest records kept"
        ).mkString(" ")
      )
      .whenA(moved.nonEmpty)

  private def record[K, V](topic: KafkaTopic[K, V])(entry: (K, V)): ProducerRecord[Array[Byte], Array[Byte]] =
    ProducerRecord(topic.name, topic.keys.encode(entry._1), topic.values.encode(entry._2))

  private def consumerStream[K, V](topic: KafkaTopic[K, V], group: String): Stream[IO, KafkaConsumer[IO, K, V]] =
    KafkaConsumer.stream(consumerSettings(topic, group))

  private def consumerSettings[K, V](topic: KafkaTopic[K, V], group: String): ConsumerSettings[IO, K, V] = {
    val base = ConsumerSettings(decoding(topic.name, topic.keys), decoding(topic.name, topic.values))
      .withProperties(KafkaClient.measured(settings.commonProperties(name) ++ settings.consumer.kafkaProperties, metrics, name))
      .withGroupId(group)
      .withCloseTimeout(settings.consumer.closeTimeout)
    settings.consumer.pollInterval.fold(base)(base.withPollInterval)
  }

  private def decoding[A](topic: String, codec: TopicCodec[A]): Deserializer[IO, A] =
    Deserializer.instance { (_, _, bytes) =>
      IO.fromEither(codec.decode(Option(bytes).getOrElse(Array.emptyByteArray)).left.map(RecordDecodingException(topic, _)))
    }

  private def noPartitions[K, V](topic: KafkaTopic[K, V], group: String): Stream[IO, CommittableConsumerRecord[IO, K, V]] =
    Stream.exec(logF.warn(s"Group $group reads no partitions of topic ${topic.name} on Kafka client $name"))
}

/** Opening of Kafka clients. */
object KafkaClient {

  /** The client named `name` with its producer and admin client, closed with the resource. */
  def resource(name: String, settings: KafkaClientSettings, metrics: Option[KafkaMetricsRegistry] = None): ResourceIO[KafkaClient] =
    for {
      producer <- KafkaProducer.resource(producerSettings(name, settings, metrics))
      admin    <- KafkaAdmin.resource(name, settings)
    } yield KafkaClient(name, settings, producer, admin, metrics)

  /** `properties` with the reporter of `metrics` when there is one. */
  def measured(properties: Map[String, String], metrics: Option[KafkaMetricsRegistry], name: String): Map[String, String] =
    metrics.fold(properties)(KafkaMetricsReporter.connected(properties, _, name))

  private def producerSettings(
    name:     String,
    settings: KafkaClientSettings,
    metrics:  Option[KafkaMetricsRegistry]
  ): ProducerSettings[IO, Array[Byte], Array[Byte]] =
    ProducerSettings[IO, Array[Byte], Array[Byte]]
      .withProperties(measured(settings.commonProperties(name) ++ settings.producer.kafkaProperties, metrics, name))
      .withCloseTimeout(settings.producer.closeTimeout)
}
