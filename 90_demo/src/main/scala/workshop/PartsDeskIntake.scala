package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.annotation.Slf4s
import dev.coilix.demo.vehicle.Vin
import dev.coilix.kafka.KafkaClients
import dev.coilix.kafka.KafkaTopic
import dev.coilix.processing.Shard
import dev.coilix.processing.annotation.Processor
import dev.coilix.processing.kafka.KafkaProcessor
import fs2.Pipe
import fs2.kafka.CommittableConsumerRecord
import fs2.kafka.CommittableOffset
import scala.concurrent.duration.DurationInt

/**
 * Reads the check-ins that [[dev.coilix.demo.workshop.CheckInFeed]] announces on Kafka and queues the vehicles at the
 * [[dev.coilix.demo.workshop.PartsDesk]] in batches of five, or every two seconds.
 *
 * Each of the three partitions of [[dev.coilix.demo.workshop.WorkshopTopics.checkIns]] is a slot, so with
 * `coilix.processors.parts-desk-intake.shards` the partitions split between shards and replicas. The processor is disabled
 * in `application.yaml`, because the demo runs without Kafka unless `coilix.kafka.clients.default` is configured.
 *
 * @param clients
 *   the Kafka clients of the application
 * @param desk
 *   the parts desk that queues the vehicles
 */
@Processor
@Slf4s
case class PartsDeskIntake(clients: KafkaClients, desk: PartsDesk) extends KafkaProcessor[String, CheckInAnnouncement] {

  override val id: WorkshopProcessor = WorkshopProcessor.PartsDeskIntake

  override val topic: KafkaTopic[String, CheckInAnnouncement] = WorkshopTopics.checkIns

  override def flow(shard: Shard): Pipe[IO, CommittableConsumerRecord[IO, String, CheckInAnnouncement], CommittableOffset[IO]] =
    _.groupWithin(5, 2.seconds).evalMap(batch => queued(batch.toList.map(_.record.key)).as(batch.map(_.offset))).unchunks

  private def queued(vins: List[String]): IO[Unit] =
    IO(desk.prepare(vins.map(Vin(_)))) *> logF.info(s"Parts desk prepares ${vins.mkString(", ")}")
}
