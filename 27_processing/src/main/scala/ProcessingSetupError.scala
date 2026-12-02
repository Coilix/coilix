package dev.coilix.processing

import dev.coilix.common.CoilixException
import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable
import dev.coilix.config.ConfigurationException

/**
 * A predictable reason why the processors of the application cannot be set up, returned by
 * [[dev.coilix.processing.ProcessorSettings.resolve]] and [[dev.coilix.processing.ShardAssignment.named]].
 *
 * The `processorManager` bean is the top layer of the setup: it fails its creation with the
 * [[dev.coilix.processing.ProcessingSetupError.exception]] of the error, which stops the startup.
 */
enum ProcessingSetupError extends Translatable {

  /**
   * A setting of a processor is out of range or unknown.
   *
   * @param processor
   *   the name of the processor
   * @param problem
   *   what is wrong, such as `has 0 shards, at least 1 is needed`
   */
  case InvalidSettings(processor: String, problem: String)

  /**
   * A setting in the code of an [[dev.coilix.processing.ElementProcessor]] is out of range, such as a concurrency of 0 or an
   * empty batch.
   *
   * @param processor
   *   the name of the processor
   * @param processorClass
   *   the class of the processor
   * @param problems
   *   what is wrong
   */
  case InvalidDefinition(processor: String, processorClass: Class[?], problems: List[String])

  /**
   * The [[dev.coilix.processing.FailureHandling]] of an [[dev.coilix.processing.ElementProcessor]] has rules that would break
   * its consistency, such as dropping elements at the `Acknowledge` stage.
   *
   * @param processor
   *   the name of the processor
   * @param processorClass
   *   the class of the processor
   * @param problems
   *   what is wrong with each rule
   */
  case InvalidFailureHandling(processor: String, processorClass: Class[?], problems: List[String])

  /**
   * The configured shard assignment is none of `round-robin`, `range`, `all` and `pinned`.
   *
   * @param name
   *   the configured name
   */
  case UnknownAssignment(name: String)

  /**
   * Several classes with `@Processor` have the same identifier.
   *
   * @param id
   *   the shared identifier
   * @param classes
   *   the names of the classes, sorted
   */
  case DuplicateIdentifier(id: String, classes: List[String])

  /**
   * No engine runs the processor.
   *
   * @param processor
   *   the name of the processor
   * @param processorClass
   *   the class of the processor
   */
  case NoEngine(processor: String, processorClass: Class[?])

  /**
   * More than one engine runs the processor.
   *
   * @param processor
   *   the name of the processor
   * @param processorClass
   *   the class of the processor
   * @param engines
   *   the names of the engines
   */
  case SeveralEngines(processor: String, processorClass: Class[?], engines: List[String])

  /** The message of this error from [[dev.coilix.processing.ProcessingMessages]]; its English text is the [[message]]. */
  override def text: Message =
    this match {
      case error: InvalidSettings        => ProcessingMessages.invalidSettings(error)
      case error: InvalidDefinition      => ProcessingMessages.invalidDefinition(error)
      case error: InvalidFailureHandling => ProcessingMessages.invalidFailureHandling(error)
      case error: UnknownAssignment      => ProcessingMessages.unknownAssignment(error)
      case error: DuplicateIdentifier    => ProcessingMessages.duplicateIdentifier(error)
      case error: NoEngine               => ProcessingMessages.noEngine(error)
      case error: SeveralEngines         => ProcessingMessages.severalEngines(error)
    }

  /** The description of this error: the English text of its message. */
  def message: String = text.default

  /**
   * The exception that reports this error to code that throws: a [[dev.coilix.config.ConfigurationException]] for settings
   * and an [[dev.coilix.processing.InvalidProcessorException]] for processors.
   */
  def exception: CoilixException =
    this match {
      case InvalidSettings(_, _) | UnknownAssignment(_) => ConfigurationException(message)
      case _                                            => InvalidProcessorException(message)
    }
}
