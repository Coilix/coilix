package dev.coilix.kafka

/**
 * A metric of a Kafka client now, as the client itself measures it.
 *
 * @param client
 *   the name of the client under `coilix.kafka.clients`
 * @param consumerGroup
 *   the group of a consumer, none for a producer or an admin client
 * @param group
 *   the group of the metric in Kafka, such as `consumer-fetch-manager-metrics`
 * @param name
 *   the name of the metric in Kafka, such as `records-lag`
 * @param tags
 *   the tags of the metric in Kafka, such as `topic` and `partition`
 */
case class KafkaMetricValue(
  client:        String,
  consumerGroup: Option[String],
  group:         String,
  name:          String,
  tags:          Map[String, String],
  value:         Double
)
