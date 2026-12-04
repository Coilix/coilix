package dev.coilix.security

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate
import dev.coilix.common.i18n.MessageText

/** The messages of [[dev.coilix.security.AuthenticationError]], with keys under `coilix.security`. */
@Registered
object SecurityMessages extends MessageCatalog("coilix.security") {

  /** The message of [[dev.coilix.security.AuthenticationError.MissingCredentials]]. */
  val missingCredentials: MessageText = MessageText("The request has no credentials")

  /** The message of [[dev.coilix.security.AuthenticationError.InvalidCredentials]]. */
  val invalidCredentials: MessageTemplate[AuthenticationError.InvalidCredentials] =
    MessageTemplate[AuthenticationError.InvalidCredentials]("The credentials are not valid: %s")(_.reason)

  /** The message of [[dev.coilix.security.AuthenticationError.Unavailable]]. */
  val unavailable: MessageTemplate[AuthenticationError.Unavailable] =
    MessageTemplate[AuthenticationError.Unavailable]("The credentials could not be checked: %s")(_.reason)
}
