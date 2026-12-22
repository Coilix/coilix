package dev.coilix.kafka

import dev.coilix.common.id.IdCodec
import java.nio.charset.StandardCharsets
import java.util.concurrent.ThreadLocalRandom
import org.apache.kafka.clients.producer.Partitioner
import org.apache.kafka.common.Cluster
import org.apache.kafka.common.utils.Utils

/**
 * The partitioner of the producers of Coilix: a record whose key is the text of an identifier made by Coilix goes to the
 * partition of the [[dev.coilix.common.id.Bucket]] of the identifier, `bucket % partitions`. Identifiers that share a bucket,
 * such as an order made with `OrderId.newIdRoutedBy(ownerId)` and its owner, land in the same partition of every topic with
 * the same number of partitions, and so in the same shard of a Kafka processor.
 *
 * Any other key goes to the partition the Kafka client would choose, the murmur2 hash of its bytes, so the partitions of other
 * keys stay the same, and a record without a key goes to a random partition. A key is read as an identifier when its bytes
 * are the UTF-8 text of one, as the codec `TopicCodec[String].imap(OrderId(_))(_.value)` writes it.
 *
 * Every [[dev.coilix.kafka.KafkaClient]] sets it as the `partitioner.class` of its producer; `partitioner.class` in the
 * `properties` of the producer settings replaces it.
 */
case class IdPartitioner() extends Partitioner {

  override def partition(
    topic:      String,
    key:        Any,
    keyBytes:   Array[Byte],
    value:      Any,
    valueBytes: Array[Byte],
    cluster:    Cluster
  ): Int = {
    val partitions = cluster.partitionsForTopic(topic).size
    Option(keyBytes).fold(ThreadLocalRandom.current.nextInt(partitions))(IdPartitioner.partitionOf(_, partitions))
  }

  override def configure(configs: java.util.Map[String, ?]): Unit = ()

  override def close(): Unit = ()
}

/** The partition of a key. */
object IdPartitioner {

  /** The partition of the key `bytes` among `partitions`: of its bucket for an identifier, of its murmur2 hash otherwise. */
  def partitionOf(bytes: Array[Byte], partitions: Int): Int =
    bucketOf(bytes).fold(Utils.toPositive(Utils.murmur2(bytes)) % partitions)(_.among(partitions))

  private def bucketOf(bytes: Array[Byte]) =
    Option
      .when(bytes.length == IdCodec.Length)(String(bytes, StandardCharsets.UTF_8))
      .flatMap(IdCodec.decode)
      .map(_.bucket)
}
