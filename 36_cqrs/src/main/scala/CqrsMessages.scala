package dev.coilix.cqrs

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of the command line, with keys under `coilix.cqrs`. */
@Registered
object CqrsMessages extends MessageCatalog("coilix.cqrs") {

  /** The message of [[dev.coilix.cqrs.CommandFailure.Invalid]]. */
  val invalid: MessageTemplate[CommandFailure.Invalid] =
    MessageTemplate[CommandFailure.Invalid]("The command is not valid: %s")(_.violations.mkString("; "))

  /** The message of [[dev.coilix.cqrs.CommandFailure.NotFound]]. */
  val notFound: MessageTemplate[CommandFailure.NotFound] =
    MessageTemplate[CommandFailure.NotFound]("Nothing is stored under the key %s")(_.key)

  /** The message of [[dev.coilix.cqrs.CommandFailure.AlreadyExists]]. */
  val alreadyExists: MessageTemplate[CommandFailure.AlreadyExists] =
    MessageTemplate[CommandFailure.AlreadyExists]("Something is already stored under the key %s")(_.key)

  /** The message of [[dev.coilix.cqrs.CommandFailure.Conflict]]. */
  val conflict: MessageTemplate[CommandFailure.Conflict] =
    MessageTemplate[CommandFailure.Conflict]("Other changes of the state under the key %s did not let the command save it")(
      _.key
    )

  /** The message of [[dev.coilix.cqrs.CommandFailure.Forbidden]]. */
  val forbidden: MessageTemplate[CommandFailure.Forbidden] =
    MessageTemplate[CommandFailure.Forbidden]("The command may not change the state under the key %s")(_.key)

  /** The message of [[dev.coilix.cqrs.CommandFailure.EffectsFailed]]. */
  val effectsFailed: MessageTemplate[CommandFailure.EffectsFailed] =
    MessageTemplate[CommandFailure.EffectsFailed]("The state under the key %s was saved, but its effects failed: %s")(
      _.key,
      _.cause.text.default
    )

  /** The message of a registered command whose states have no command line. */
  val missingLine: MessageTemplate[MissingLine] =
    MessageTemplate[MissingLine]("The command %s has no command line for the states of type %s")(_.command, _.stateType)

  /** The message of a registered command whose states have more than one command line. */
  val ambiguousLine: MessageTemplate[AmbiguousLine] =
    MessageTemplate[AmbiguousLine]("The command %s has more than one command line for the states of type %s")(
      _.command,
      _.stateType
    )
}
