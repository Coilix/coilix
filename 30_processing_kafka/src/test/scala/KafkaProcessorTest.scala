package dev.coilix.processing.kafka

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.cluster.Member
import dev.coilix.kafka.KafkaClientSettings
import dev.coilix.kafka.KafkaClients
import dev.coilix.kafka.KafkaCommitSettings
import dev.coilix.kafka.KafkaSettings
import dev.coilix.kafka.KafkaTopic
import dev.coilix.kafka.TopicSettings
import dev.coilix.processing.Shard
import dev.coilix.processing.SlotSet
import java.time.Instant
import java.util.UUID
import munit.CatsEffectSuite
import org.apache.kafka.common.TopicPartition
import scala.concurrent.duration.DurationInt

final class KafkaProcessorTest extends CatsEffectSuite {

  override def munitIOTimeout: scala.concurrent.duration.Duration = 90.seconds

  private val broker = ResourceSuiteLocalFixture("kafka", EmbeddedBroker.resource)

  override def munitFixtures: Seq[munit.AnyFixture[?]] = List(broker)

  private val replica = Member(0, "replica-0", None, Instant.EPOCH, "test")

  private def clients: Resource[IO, KafkaClients] = {
    val commitOnlyAtTheEnd = KafkaCommitSettings(maxBatch = 10000, maxInterval = 1.hour)
    KafkaClients.resource(
      KafkaSettings(Map(KafkaClients.Default -> KafkaClientSettings(bootstrapServers = broker(), commit = commitOnlyAtTheEnd)))
    )
  }

  private def shipments: KafkaTopic[String, String] =
    KafkaTopic(s"shipments-${UUID.randomUUID()}", settings = TopicSettings(partitions = 3))

  private def processor(kafka: KafkaClients, topic: KafkaTopic[String, String]): IO[ShipmentLoading] =
    IO.ref(List.empty[(Int, String)]).map(ShipmentLoading(kafka, topic, _))

  private def shard(index: Int, count: Int, slots: Int = 3): IO[Shard] =
    Shard.create(ShipmentLoading.Id, SlotSet(index, count, slots), replica)

  private def published(kafka: KafkaClients, topic: KafkaTopic[String, String]): IO[Map[TopicPartition, Long]] =
    kafka.forTopic(topic).admin.createTopics(List(topic)) *>
      kafka
        .forTopic(topic)
        .publishAll(topic, (1 to 30).toList.map(i => s"key-$i" -> s"shipment-$i"))
        .map(_.groupMapReduce(confirmed => TopicPartition(topic.name, confirmed.partition))(_ => 1L)(_ + _))

  private def awaitLoaded(loading: ShipmentLoading, count: Long): IO[Unit] =
    loading.loaded.get.map(_.size >= count).ifM(IO.unit, IO.sleep(20.millis) *> awaitLoaded(loading, count))

  test("takes the partitions of the topic as its default slots") {
    clients.use(kafka => processor(kafka, shipments).map(loading => assertEquals(loading.defaultSlots, 3)))
  }

  test("reads only the partitions of its shard and commits what it read before the consumer closes") {
    val topic = shipments
    clients.use { kafka =>
      for {
        latest    <- published(kafka, topic)
        loading   <- processor(kafka, topic)
        first     <- shard(index = 0, count = 2)
        expected   = latest.view.filterKeys(_.partition != 1).values.sum
        run       <- loading.run(first).start
        _         <- awaitLoaded(loading, expected)
        _         <- first.requestStop
        _         <- run.joinWithNever
        loaded    <- loading.loaded.get
        committed <- kafka.forTopic(topic).admin.committedOffsets(loading.group, latest.keySet)
      } yield {
        assertEquals(loaded.map(_._1).toSet, Set(0, 2))
        assertEquals(loaded.size.toLong, expected)
        assertEquals(committed, latest.removed(TopicPartition(topic.name, 1)))
      }
    }
  }

  test("continues after the offsets committed by an earlier run of the shard") {
    val topic = shipments
    clients.use { kafka =>
      for {
        latest   <- published(kafka, topic)
        loading  <- processor(kafka, topic)
        once     <- shard(index = 0, count = 1)
        run      <- loading.run(once).start
        _        <- awaitLoaded(loading, latest.values.sum)
        _        <- once.requestStop *> run.joinWithNever
        _        <- loading.loaded.set(Nil) *> kafka.forTopic(topic).publish(topic, "late", "shipment-late")
        again    <- shard(index = 0, count = 1)
        rerun    <- loading.run(again).start
        _        <- awaitLoaded(loading, 1)
        _        <- again.requestStop *> rerun.joinWithNever
        reloaded <- loading.loaded.get
      } yield assertEquals(reloaded.map(_._2), List("shipment-late"))
    }
  }

  test("waits for the stop when its shard owns no partition") {
    val topic = shipments
    clients.use { kafka =>
      for {
        _       <- kafka.forTopic(topic).admin.createTopics(List(topic))
        loading <- processor(kafka, topic)
        idle    <- shard(index = 3, count = 4, slots = 4)
        run     <- loading.run(idle).start
        early   <- run.join.timeout(500.millis).attempt
        _       <- idle.requestStop
        outcome <- run.join
      } yield {
        assert(early.isLeft, "the shard ended before its stop")
        assert(outcome.isSuccess)
      }
    }
  }
}
