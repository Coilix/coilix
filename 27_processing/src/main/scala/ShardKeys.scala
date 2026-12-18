package dev.coilix.processing

import dev.coilix.common.id.Bucket
import dev.coilix.common.id.Identifier
import java.nio.charset.StandardCharsets
import scala.util.hashing.MurmurHash3

/**
 * Stable mapping of keys to slots and of slots to shards.
 *
 * The slot of a key comes from the MurmurHash3 of its bytes, not from `hashCode`, so it stays the same between versions of
 * the JVM, Scala and the application, and the slot of an identifier from its bucket. It does not depend on the number of
 * shards or replicas:
 *
 * ```scala
 * val slot = ShardKeys.slotOf(order.shopId, slotCount = 256)
 * if (shard.slots.contains(slot)) process(order)
 * ```
 */
object ShardKeys {

  /**
   * The slot of a key of any type, from 0 until `slotCount`: of its bucket for an identifier, of its text otherwise.
   * [[dev.coilix.processing.InMemoryStateStore]] puts its keys into slots this way.
   */
  def slotOfKey(key: Any, slotCount: Int): Int =
    key match {
      case id: Identifier => slotOf(id, slotCount)
      case other => slotOf(other.toString, slotCount)
    }

  /**
   * The slot of an identifier, from 0 until `slotCount`: the slot of its [[dev.coilix.common.id.Bucket]], `bucket % slotCount`,
   * so identifiers that share a bucket share a slot, and a processor whose slots are the partitions of a Kafka topic finds an
   * identifier in the slot of the partition the partitioner of the Kafka module put it into.
   */
  def slotOf(id: Identifier, slotCount: Int): Int = {
    require(slotCount >= 1, s"slotCount must be at least 1, got $slotCount")
    Bucket.of(id).among(slotCount)
  }

  /** The slot of a text key, from 0 until `slotCount`. */
  def slotOf(key: String, slotCount: Int): Int = slotOf(key.getBytes(StandardCharsets.UTF_8), slotCount)

  /** The slot of a key given as bytes, from 0 until `slotCount`. */
  def slotOf(key: Array[Byte], slotCount: Int): Int = {
    require(slotCount >= 1, s"slotCount must be at least 1, got $slotCount")
    Math.floorMod(MurmurHash3.bytesHash(key), slotCount)
  }

  /** The shard that owns the slot when the processor has `shardCount` shards. */
  def shardOf(slot: Int, shardCount: Int): Int = {
    require(shardCount >= 1, s"shardCount must be at least 1, got $shardCount")
    Math.floorMod(slot, shardCount)
  }
}
