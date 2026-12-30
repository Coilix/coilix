package dev.coilix.processing.kafka

import cats.data.NonEmptySet
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.kafka.KafkaClient
import dev.coilix.kafka.KafkaTopic
import dev.coilix.processing.Shard
import dev.coilix.processing.ShardKeys
import fs2.Pipe
import fs2.Stream
import fs2.kafka.CommittableConsumerRecord
import fs2.kafka.CommittableOffset
import fs2.kafka.KafkaConsumer
import scala.collection.immutable.SortedSet

/**
 * Reads the partitions of a topic that belong to a shard, through a flow whose offsets it commits.
 *
 * Before reading, the client applies `removed-offsets` of its consumer settings to the offsets of the group in the
 * partitions of the shard (see [[dev.coilix.kafka.KafkaClient.prepareOffsets]]). The consumer stays open until the commits
 * end: the stop signal of the shard only stops the fetching with `stopConsuming`,
 * so the records already fetched reach the flow and their offsets the commits before the consumer closes.
 */
@Slf4s
private[kafka] case class PartitionReader[K, V](client: KafkaClient, topic: KafkaTopic[K, V], group: String) {

  def read(shard: Shard, flow: Pipe[IO, CommittableConsumerRecord[IO, K, V], CommittableOffset[IO]]): IO[Unit] =
    client.consumer(topic, group).use { consumer =>
      partitionsOf(consumer, shard).flatMap(partitions => readAssigned(consumer, shard, flow, partitions))
    }

  private def partitionsOf(consumer: KafkaConsumer[IO, K, V], shard: Shard): IO[List[Int]] =
    consumer
      .partitionsFor(topic.name)
      .map(_.map(_.partition()).sorted)
      .flatTap(warnIfNotSlots(shard, _))
      .map(_.filter(partition => ShardKeys.shardOf(partition, shard.count) == shard.index))

  private def readAssigned(
    consumer:   KafkaConsumer[IO, K, V],
    shard:      Shard,
    flow:       Pipe[IO, CommittableConsumerRecord[IO, K, V], CommittableOffset[IO]],
    partitions: List[Int]
  ): IO[Unit] =
    NonEmptySet.fromSet(SortedSet.from(partitions)).fold(idle(shard)) { assigned =>
      consumer.assign(topic.name, assigned) *>
        client.prepareOffsets(topic, group, partitions.toSet) *>
        logF.info(s"$shard reads partitions ${partitions.mkString(", ")} of ${topic.name}") *>
        consumed(consumer, shard, flow)
    }

  private def consumed(
    consumer: KafkaConsumer[IO, K, V],
    shard:    Shard,
    flow:     Pipe[IO, CommittableConsumerRecord[IO, K, V], CommittableOffset[IO]]
  ): IO[Unit] =
    consumer.records
      .chunks
      .pauseWhen(shard.pauseSignal)
      .evalTap(chunk => shard.metrics.recordReceived(chunk.size.toLong))
      .unchunks
      .through(flow)
      .chunks
      .evalTap(chunk => shard.metrics.recordProcessed(chunk.size.toLong))
      .unchunks
      .through(client.commits)
      .concurrently(Stream.eval(shard.stopped *> consumer.stopConsuming))
      .compile
      .drain

  private def idle(shard: Shard): IO[Unit] =
    logF.warn(s"$shard owns no partition of ${topic.name} and waits until it stops") *> shard.stopped

  private def warnIfNotSlots(shard: Shard, partitions: List[Int]): IO[Unit] =
    logF
      .warn(
        List(
          s"Topic ${topic.name} has ${partitions.size} partitions but processor ${shard.processor.name} has",
          s"${shard.slots.slotCount} slots; the shards read every partition of the topic"
        ).mkString(" ")
      )
      .whenA(partitions.size != shard.slots.slotCount)
}
