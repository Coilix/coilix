package dev.coilix.security

/**
 * A bearer token, such as from the `Authorization: Bearer` header.
 *
 * @param token
 *   the token, without the scheme
 */
case class BearerToken(token: String) extends Credentials {

  /** The credentials as text without the token, for logs. */
  override def toString: String = "BearerToken(***)"
}
