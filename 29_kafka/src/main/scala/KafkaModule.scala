package dev.coilix.kafka

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/**
 * Adds the [[dev.coilix.kafka.KafkaClients]] of `coilix.kafka.clients` when `coilix-kafka` is on the classpath.
 *
 * It can be disabled with `coilix.modules.kafka.enabled = false`.
 */
@Registered
object KafkaModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[KafkaConfiguration])
}
