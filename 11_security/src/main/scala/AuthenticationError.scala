package dev.coilix.security

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/** Why the [[dev.coilix.security.Authenticator]] did not find a principal. */
enum AuthenticationError extends Translatable {

  /** The request has no credentials. */
  case MissingCredentials

  /**
   * The credentials are not valid, for example a token that expired or has a wrong signature.
   *
   * @param reason
   *   why, safe to log but not meant for the caller
   */
  case InvalidCredentials(reason: String)

  /**
   * The credentials could not be checked, for example because the identity provider cannot be reached.
   *
   * @param reason
   *   why, safe to log but not meant for the caller
   */
  case Unavailable(reason: String)

  /** The message of this error from [[dev.coilix.security.SecurityMessages]]; its English text is the [[message]]. */
  override def text: Message =
    this match {
      case MissingCredentials => SecurityMessages.missingCredentials.message
      case error: InvalidCredentials => SecurityMessages.invalidCredentials(error)
      case error: Unavailable        => SecurityMessages.unavailable(error)
    }

  /** The description of this error: the English text of its message. */
  def message: String = text.default
}
