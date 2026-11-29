package dev.coilix.processing.kafka

import cats.effect.IO
import cats.effect.Resource
import io.github.embeddedkafka.EmbeddedKafka
import io.github.embeddedkafka.EmbeddedKafkaConfig

/** A Kafka broker in the test JVM on free ports. */
object EmbeddedBroker {

  /** The bootstrap servers of a broker that stops with the resource. */
  def resource: Resource[IO, String] =
    Resource
      .make(IO.blocking(EmbeddedKafka.start()(using EmbeddedKafkaConfig(kafkaPort = 0, zooKeeperPort = 0))))(broker =>
        IO.blocking(broker.stop(true))
      )
      .map(broker => s"localhost:${broker.config.kafkaPort}")
}
