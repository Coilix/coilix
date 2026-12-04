package dev.coilix.config

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of [[dev.coilix.config.ConfigError]], with keys under `coilix.config`. */
@Registered
object ConfigMessages extends MessageCatalog("coilix.config") {

  /** The message of [[dev.coilix.config.ConfigError.Unparsable]]. */
  val unparsable: MessageTemplate[ConfigError.Unparsable] =
    MessageTemplate[ConfigError.Unparsable]("Cannot parse configuration %s: %s")(_.source, _.reason)

  /** The message of [[dev.coilix.config.ConfigError.Unresolved]]. */
  val unresolved: MessageTemplate[ConfigError.Unresolved] =
    MessageTemplate[ConfigError.Unresolved]("Cannot resolve configuration: %s")(_.reason)

  /** The message of [[dev.coilix.config.ConfigError.Unreadable]]. */
  val unreadable: MessageTemplate[ConfigError.Unreadable] =
    MessageTemplate[ConfigError.Unreadable]("Cannot read configuration '%s': %s")(_.path, _.reason)

  /** The message of [[dev.coilix.config.ConfigError.Missing]]. */
  val missing: MessageTemplate[ConfigError.Missing] =
    MessageTemplate[ConfigError.Missing]("Missing configuration '%s' (expected %s)")(_.path, _.target.getName)

  /** The message of [[dev.coilix.config.ConfigError.UnsupportedScalar]]. */
  val unsupportedScalar: MessageTemplate[ConfigError.UnsupportedScalar] =
    MessageTemplate[ConfigError.UnsupportedScalar]("Cannot read configuration '%s' as %s")(_.path, _.target.getName)

  /** The message of [[dev.coilix.config.ConfigError.UnsupportedTarget]]. */
  val unsupportedTarget: MessageTemplate[ConfigError.UnsupportedTarget] =
    MessageTemplate[ConfigError.UnsupportedTarget]("Cannot bind configuration '%s' to %s")(_.path, _.target.getName)

  /** The message of [[dev.coilix.config.ConfigError.UnsupportedCollection]]. */
  val unsupportedCollection: MessageTemplate[ConfigError.UnsupportedCollection] =
    MessageTemplate[ConfigError.UnsupportedCollection]("Cannot bind configuration '%s' to collection %s")(
      _.path,
      _.collection.getName
    )

  /** The message of [[dev.coilix.config.ConfigError.InvalidValue]]. */
  val invalidValue: MessageTemplate[ConfigError.InvalidValue] =
    MessageTemplate[ConfigError.InvalidValue]("Cannot bind configuration '%s' to %s: %s")(_.path, _.target.getName, _.reason)

  /** The message of [[dev.coilix.config.ConfigError.UnknownClass]]. */
  val unknownClass: MessageTemplate[ConfigError.UnknownClass] =
    MessageTemplate[ConfigError.UnknownClass]("Class '%s' configured at '%s.class' cannot be loaded")(_.className, _.path)

  /** The message of [[dev.coilix.config.ConfigError.IncompatibleClass]]. */
  val incompatibleClass: MessageTemplate[ConfigError.IncompatibleClass] =
    MessageTemplate[ConfigError.IncompatibleClass]("Class '%s' configured at '%s.class' is not a %s")(
      _.configured.getName,
      _.path,
      _.target.getName
    )

  /** The message of [[dev.coilix.config.ConfigError.AbstractTarget]]. */
  val abstractTarget: MessageTemplate[ConfigError.AbstractTarget] =
    MessageTemplate[ConfigError.AbstractTarget]("Configuration '%s' binds to abstract type %s, set '%s.class' to a concrete class")(
      _.path,
      _.target.getName,
      _.path
    )

  /** The message of [[dev.coilix.config.ConfigError.AmbiguousConstructor]]. */
  val ambiguousConstructor: MessageTemplate[ConfigError.AmbiguousConstructor] =
    MessageTemplate[ConfigError.AmbiguousConstructor]("%s bound at '%s' needs one public constructor or one marked @Autowired")(
      _.target.getName,
      _.path
    )

  /** The message of [[dev.coilix.config.ConfigError.CreationFailed]]. */
  val creationFailed: MessageTemplate[ConfigError.CreationFailed] =
    MessageTemplate[ConfigError.CreationFailed]("Cannot create %s from configuration '%s': %s")(
      _.target.getName,
      _.path,
      _.cause.toString
    )

  /** The message of [[dev.coilix.config.ConfigError.TypeMismatch]]. */
  val typeMismatch: MessageTemplate[ConfigError.TypeMismatch] =
    MessageTemplate[ConfigError.TypeMismatch]("Configuration '%s' is %s, not %s")(_.path, _.actual.getName, _.target.getName)
}
