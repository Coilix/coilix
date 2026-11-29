package dev.coilix.processing.kafka

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.kafka.KafkaClients
import dev.coilix.kafka.KafkaTopic
import dev.coilix.processing.ProcessorId
import dev.coilix.processing.Shard
import fs2.Pipe
import fs2.kafka.CommittableConsumerRecord
import fs2.kafka.CommittableOffset

/** A processor of the tests that notes the partition and value of every record it reads. */
case class ShipmentLoading(clients: KafkaClients, topic: KafkaTopic[String, String], loaded: Ref[IO, List[(Int, String)]])
    extends KafkaProcessor[String, String] {

  override val id: ProcessorId = ShipmentLoading.Id

  override def flow(shard: Shard): Pipe[IO, CommittableConsumerRecord[IO, String, String], CommittableOffset[IO]] =
    _.evalMap(record => loaded.update(_ :+ (record.record.partition -> record.record.value)).as(record.offset))
}

/** The identifier of [[dev.coilix.processing.kafka.ShipmentLoading]]. */
object ShipmentLoading {

  /** The processor `shipment-loading`. */
  case object Id extends ProcessorId
}
