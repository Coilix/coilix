package com.example
package kafka

import cats.effect.IO
import com.example.processing.ShopProcessor
import dev.coilix.kafka.KafkaClients
import dev.coilix.kafka.KafkaTopic
import dev.coilix.processing.Shard
import dev.coilix.processing.annotation.Processor
import dev.coilix.processing.kafka.KafkaProcessor
import fs2.Pipe
import fs2.kafka.CommittableConsumerRecord
import fs2.kafka.CommittableOffset
import scala.concurrent.duration.DurationInt

@Processor
case class OrderArchiving(clients: KafkaClients, archive: OrderArchive) extends KafkaProcessor[String, String] {
  override val id: ShopProcessor = ShopProcessor.OrderArchiving

  override val topic: KafkaTopic[String, String] = ShopTopics.orders

  override def flow(shard: Shard): Pipe[IO, CommittableConsumerRecord[IO, String, String], CommittableOffset[IO]] =
    _.groupWithin(50, 5.seconds)
      .evalMap(batch => archive.saveAll(batch.toList.map(_.record.value)).as(batch.map(_.offset)))
      .unchunks
}
