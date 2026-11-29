package dev.coilix.processing.kafka

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.kafka.KafkaAdmin
import fs2.kafka.KafkaConsumer
import org.apache.kafka.common.TopicPartition

/**
 * Moves the reading of a shard past the offsets that the retention of the topic already removed.
 *
 * A group that did not read a partition for longer than its retention keeps an offset before the oldest record still on the
 * broker. The consumer would then follow `auto.offset.reset`: skip to the end with `latest`, or fail with `none`. Instead the
 * shard starts such partitions at their oldest record, so it loses only what the retention removed. Partitions without a
 * committed offset are left to `auto.offset.reset`.
 */
@Slf4s
private[kafka] case class RetainedOffsets(admin: KafkaAdmin, group: String) {

  def recover[K, V](consumer: KafkaConsumer[IO, K, V], partitions: Set[TopicPartition]): IO[Unit] =
    drifted(partitions).flatMap(_.toList.sortBy(_._1.partition).traverse_((partition, oldest) => seek(consumer, partition, oldest)))

  def drifted(partitions: Set[TopicPartition]): IO[Map[TopicPartition, Long]] =
    (admin.committedOffsets(group, partitions), admin.earliestOffsets(partitions)).mapN { (committed, earliest) =>
      committed.flatMap((partition, offset) => earliest.get(partition).filter(offset < _).map(partition -> _))
    }

  private def seek[K, V](consumer: KafkaConsumer[IO, K, V], partition: TopicPartition, oldest: Long): IO[Unit] =
    consumer.seek(partition, oldest) *>
      logF.warn(
        s"Group $group starts $partition at $oldest, the oldest record kept, because the retention removed its committed offset"
      )
}
