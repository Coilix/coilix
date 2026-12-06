package dev.coilix.security

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/**
 * Why a [[dev.coilix.security.PrincipalMapper]] does not make the user of the application for a principal, with a text of a
 * message catalog of the application. The modules that serve requests answer it: `web` with `401`, `403` or `503`.
 */
enum UserRefusal extends Translatable {

  /** The application does not accept the principal as a user, for example because its session was revoked. */
  case Unauthenticated(text: Message)

  /** The application knows the principal but does not let it in, for example a blocked account or a foreign organization. */
  case Forbidden(text: Message)

  /** The user cannot be made now, for example because the store of users does not answer. */
  case Unavailable(text: Message)
}
