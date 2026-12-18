package dev.coilix.kafka

import dev.coilix.common.id.Bucket
import java.nio.charset.StandardCharsets
import munit.CatsEffectSuite
import org.apache.kafka.clients.producer.internals.BuiltInPartitioner

final class IdPartitionerTest extends CatsEffectSuite {

  private def bytesOf(text: String): Array[Byte] = text.getBytes(StandardCharsets.UTF_8)

  test("puts an identifier into the partition of its bucket") {
    ParcelId.newIdIn(Bucket(301)).map { id =>
      assertEquals(IdPartitioner.partitionOf(bytesOf(id.value), 12), 301 % 12)
    }
  }

  test("puts identifiers routed by another one into its partition") {
    for {
      owner  <- ParcelId.newId
      parcel <- ParcelId.newIdRoutedBy(owner)
    } yield assertEquals(
      IdPartitioner.partitionOf(bytesOf(parcel.value), 7),
      IdPartitioner.partitionOf(bytesOf(owner.value), 7)
    )
  }

  test("puts other keys where the Kafka client would put them") {
    List("order-1", "", "x" * 28).foreach { key =>
      assertEquals(IdPartitioner.partitionOf(bytesOf(key), 5), BuiltInPartitioner.partitionForKey(bytesOf(key), 5))
    }
  }
}
