package dev.coilix.processing

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.cluster.ReplicaIdentity
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment
import dev.coilix.context.CollectedComponents
import dev.coilix.events.EventPublisher

/**
 * The beans of the `processing` module: `processingSettings`, `deadLetterQueue`, `fiberEngine`, which runs the shards of
 * processors on fibers, and `processorManager`.
 */
@Configuration
final class ProcessingConfiguration {

  /** The settings under `coilix.processors`, or the defaults in a context without an environment. */
  @Bean
  def processingSettings(environment: Option[Environment]): ProcessingSettings =
    environment.fold(ProcessingSettings())(ProcessingSettings.from)

  /**
   * The [[dev.coilix.processing.InMemoryDeadLetterQueue]] with `coilix.processors.dead-letter-capacity` entries, unless the
   * application has its own [[dev.coilix.processing.DeadLetterQueue]].
   */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[DeadLetterQueue]))
  def deadLetterQueue(settings: ProcessingSettings): IO[InMemoryDeadLetterQueue] =
    InMemoryDeadLetterQueue.create(settings.deadLetterCapacity)

  /** The engine of the processors of this module, whose fibers are cancelled when the context closes. */
  @Bean
  def fiberEngine(deadLetters: DeadLetterQueue): ResourceIO[FiberEngine] = FiberEngine.resource(deadLetters)

  /** The manager of every processor, which closes the processors when the context closes. */
  @Bean
  def processorManager(
    collected: CollectedComponents,
    engines:   List[ProcessorEngine],
    identity:  ReplicaIdentity,
    settings:  ProcessingSettings,
    publisher: Option[EventPublisher]
  ): ResourceIO[DefaultProcessorManager] =
    DefaultProcessorManager.resource(collected, engines, identity, settings, publisher)
}
