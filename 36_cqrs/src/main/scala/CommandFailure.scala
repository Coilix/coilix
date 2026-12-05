package dev.coilix.cqrs

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable
import dev.coilix.common.validation.Violation

/**
 * The errors of the command line in a ready-made type, for applications that have no error type of their own; its
 * [[dev.coilix.cqrs.CommandErrors]] is a given.
 */
enum CommandFailure extends Translatable {

  /** The command broke its rules. */
  case Invalid(violations: List[Violation])

  /** The command needs a state, but its key has none. */
  case NotFound(key: String)

  /** The command creates a state, but its key already has one. */
  case AlreadyExists(key: String)

  /** Other commands kept changing the state while this one tried to save it. */
  case Conflict(key: String)

  /** The caller may not run the command on the state. */
  case Forbidden(key: String)

  /** The logic of the command refused it. */
  case Rejected(reason: Message)

  /** The state was saved, but the effects after saving failed. */
  case EffectsFailed(key: String, cause: CommandFailure)

  override def text: Message =
    this match {
      case error: Invalid       => CqrsMessages.invalid(error)
      case error: NotFound      => CqrsMessages.notFound(error)
      case error: AlreadyExists => CqrsMessages.alreadyExists(error)
      case error: Conflict      => CqrsMessages.conflict(error)
      case error: Forbidden     => CqrsMessages.forbidden(error)
      case Rejected(reason) => reason
      case error: EffectsFailed => CqrsMessages.effectsFailed(error)
    }
}
