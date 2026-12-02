package dev.coilix.processing

import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of [[dev.coilix.processing.ProcessingSetupError]] and [[dev.coilix.processing.ProcessorError]], with keys under `coilix.processing`. */
object ProcessingMessages extends MessageCatalog("coilix.processing") {

  /** The message of [[dev.coilix.processing.ProcessingSetupError.InvalidSettings]]. */
  val invalidSettings: MessageTemplate[ProcessingSetupError.InvalidSettings] =
    MessageTemplate[ProcessingSetupError.InvalidSettings]("Processor %s %s")(_.processor, _.problem)

  /** The message of [[dev.coilix.processing.ProcessingSetupError.InvalidDefinition]]. */
  val invalidDefinition: MessageTemplate[ProcessingSetupError.InvalidDefinition] =
    MessageTemplate[ProcessingSetupError.InvalidDefinition]("Processor %s (%s) is invalid: %s")(
      _.processor,
      _.processorClass.getName,
      _.problems.mkString("; ")
    )

  /** The message of [[dev.coilix.processing.ProcessingSetupError.InvalidFailureHandling]]. */
  val invalidFailureHandling: MessageTemplate[ProcessingSetupError.InvalidFailureHandling] =
    MessageTemplate[ProcessingSetupError.InvalidFailureHandling]("Processor %s (%s) has invalid failure handling: %s")(
      _.processor,
      _.processorClass.getName,
      _.problems.mkString("; ")
    )

  /** The message of [[dev.coilix.processing.ProcessingSetupError.UnknownAssignment]]. */
  val unknownAssignment: MessageTemplate[ProcessingSetupError.UnknownAssignment] =
    MessageTemplate[ProcessingSetupError.UnknownAssignment](
      "Unknown shard assignment '%s', expected round-robin, range, all or pinned"
    )(_.name)

  /** The message of [[dev.coilix.processing.ProcessingSetupError.DuplicateIdentifier]]. */
  val duplicateIdentifier: MessageTemplate[ProcessingSetupError.DuplicateIdentifier] =
    MessageTemplate[ProcessingSetupError.DuplicateIdentifier]("Processors %s have the same identifier %s")(
      _.classes.mkString(" and "),
      _.id
    )

  /** The message of [[dev.coilix.processing.ProcessingSetupError.NoEngine]]. */
  val noEngine: MessageTemplate[ProcessingSetupError.NoEngine] =
    MessageTemplate[ProcessingSetupError.NoEngine](
      "Processor %s (%s) has no engine: extend IOProcessor, or add the module that runs its style of processors"
    )(_.processor, _.processorClass.getName)

  /** The message of [[dev.coilix.processing.ProcessingSetupError.SeveralEngines]]. */
  val severalEngines: MessageTemplate[ProcessingSetupError.SeveralEngines] =
    MessageTemplate[ProcessingSetupError.SeveralEngines]("Processor %s (%s) has several engines: %s")(
      _.processor,
      _.processorClass.getName,
      _.engines.mkString(", ")
    )

  /** The message of [[dev.coilix.processing.ProcessorError.NoSuchProcessor]]. */
  val noSuchProcessor: MessageTemplate[ProcessorError.NoSuchProcessor] =
    MessageTemplate[ProcessorError.NoSuchProcessor]("No processor %s: no class with @Processor has this identifier")(_.id.name)

  /** The message of [[dev.coilix.processing.ProcessorError.ShardNotOwned]] when no replica runs the shard. */
  val noSuchShard: MessageTemplate[ProcessorError.ShardNotOwned] =
    MessageTemplate[ProcessorError.ShardNotOwned]("Processor %s has no shard %s")(_.id.name, _.shard.toString)

  /** The message of [[dev.coilix.processing.ProcessorError.ShardNotOwned]] when other replicas run the shard. */
  val shardNotOwned: MessageTemplate[ProcessorError.ShardNotOwned] =
    MessageTemplate[ProcessorError.ShardNotOwned]("Shard %s of processor %s runs on replica %s, not on this one")(
      _.shard.toString,
      _.id.name,
      _.owners.mkString(", ")
    )
}
