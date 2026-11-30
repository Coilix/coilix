package dev.coilix.processing.kafka

import cats.effect.IO
import dev.coilix.kafka.KafkaClients
import dev.coilix.kafka.KafkaTopic
import dev.coilix.processing.IOProcessor
import dev.coilix.processing.Shard
import fs2.Pipe
import fs2.kafka.CommittableConsumerRecord
import fs2.kafka.CommittableOffset

/**
 * A processor that reads a Kafka topic with its shards: the partitions of the topic are the slots, and each shard reads the
 * partitions it owns, partition `p` belonging to shard `p % shards`.
 *
 * The shard reads its partitions without the balancing of the consumer group, which only keeps the committed offsets, so the
 * partitions move between replicas with the shards and not with the members of the group. The
 * [[dev.coilix.processing.kafka.KafkaProcessor.flow]] processes the records and emits the offsets of the processed ones,
 * which Coilix commits in batches by the `commit` settings of the client of the topic.
 *
 * Stopping the shard stops the fetching from Kafka, while the records already fetched go on through the flow. The offsets
 * the flow emits for them are committed, and only then the consumer closes. The flow has `drain-timeout` of the processor to
 * end, like a [[dev.coilix.processing.StreamProcessor]]. The number of slots is by default the number of partitions in
 * [[dev.coilix.kafka.TopicSettings]] of the topic; the shards always read every partition the topic has on the brokers when
 * they start. In [[dev.coilix.processing.Shard.metrics]] every record read counts as received and every offset the flow
 * emits as processed:
 *
 * ```scala
 * @Processor
 * case class OrderLoading(clients: KafkaClients, orders: OrderRepository) extends KafkaProcessor[String, Order] {
 *   override val id: ShopProcessor = ShopProcessor.OrderLoading
 *
 *   override val topic: KafkaTopic[String, Order] = ShopTopics.orders
 *
 *   override def flow(shard: Shard): Pipe[IO, CommittableConsumerRecord[IO, String, Order], CommittableOffset[IO]] =
 *     _.groupWithin(50, 5.seconds).evalMap(batch => orders.saveAll(batch.toList.map(_.record.value)).as(batch.map(_.offset)))
 *       .unchunks
 * }
 * ```
 *
 * @tparam K
 *   the type of the keys of the topic
 * @tparam V
 *   the type of the values of the topic
 */
trait KafkaProcessor[K, V] extends IOProcessor {

  /** The Kafka clients of the application, among them the client of the topic. */
  def clients: KafkaClients

  /** The topic the shards read. */
  def topic: KafkaTopic[K, V]

  /** The consumer group that keeps the committed offsets, by default the name of the processor. */
  def group: String = id.name

  /** Processes the records of the shard and emits the offsets of the processed records, in the order of their partitions. */
  def flow(shard: Shard): Pipe[IO, CommittableConsumerRecord[IO, K, V], CommittableOffset[IO]]

  /** The number of partitions in the settings of the topic. */
  override def defaultSlots: Int = topic.settings.partitions

  /** Reads the partitions of the shard through the flow and commits the emitted offsets until the shard stops. */
  final override def run(shard: Shard): IO[Unit] =
    PartitionReader(clients.forTopic(topic), topic, group).read(shard, flow(shard))
}
