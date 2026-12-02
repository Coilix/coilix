package dev.coilix.processing

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.cluster.ReplicaIdentity
import dev.coilix.common.ResourceIO
import dev.coilix.config.ConfigurationException
import dev.coilix.config.Environment
import dev.coilix.context.CollectedComponents
import dev.coilix.events.EventPublisher
import dev.coilix.metrics.Metrics

/**
 * The beans of the `processing` module: `processingSettings`, `deadLetterQueue`, `errorClassifier`, `fiberEngine`, which runs the shards of
 * processors on fibers, `processorManager` and `processingHealthIndicator`.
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

  /**
   * The [[dev.coilix.processing.ConfiguredErrorClassifier]] with the types of `coilix.processors.error-classes`, unless the
   * application has its own [[dev.coilix.processing.ErrorClassifier]].
   *
   * @throws dev.coilix.config.ConfigurationException
   *   if a listed name is not the class of an exception, which stops the startup
   */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[ErrorClassifier]))
  def errorClassifier(settings: ProcessingSettings): ConfiguredErrorClassifier =
    ConfiguredErrorClassifier
      .from(settings.errorClasses, getClass.getClassLoader)
      .fold(problem => throw ConfigurationException(problem), identity)

  /** The engine of the processors of this module, whose fibers are cancelled when the context closes. */
  @Bean
  def fiberEngine(deadLetters: DeadLetterQueue, classifier: ErrorClassifier): ResourceIO[FiberEngine] =
    FiberEngine.resource(deadLetters, classifier)

  /** The readiness of the processors in the health of the application. */
  @Bean
  def processingHealthIndicator(manager: ProcessorManager): ProcessingHealthIndicator = ProcessingHealthIndicator(manager)

  /** The manager of every processor, which closes the processors when the context closes. */
  @Bean
  def processorManager(
    collected: CollectedComponents,
    engines:   List[ProcessorEngine],
    identity:  ReplicaIdentity,
    settings:  ProcessingSettings,
    publisher: Option[EventPublisher],
    metrics:   Option[Metrics]
  ): ResourceIO[DefaultProcessorManager] =
    DefaultProcessorManager.resource(collected, engines, identity, settings, publisher, metrics.getOrElse(Metrics.noop))
}
