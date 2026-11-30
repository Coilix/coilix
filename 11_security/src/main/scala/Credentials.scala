package dev.coilix.security

/** What a request presents to prove who makes it, for the [[dev.coilix.security.Authenticator]]. */
enum Credentials {

  /** A bearer token, such as from the `Authorization: Bearer` header. */
  case Bearer(token: String)

  /** The credentials as text without their secret, for logs. */
  override def toString: String =
    this match {
      case Bearer(_) => "Bearer ***"
    }
}
