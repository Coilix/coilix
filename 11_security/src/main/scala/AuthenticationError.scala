package dev.coilix.security

/** Why the [[dev.coilix.security.Authenticator]] did not find a principal. */
enum AuthenticationError {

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

  /** The description of the error for logs. */
  def message: String =
    this match {
      case MissingCredentials         => "The request has no credentials"
      case InvalidCredentials(reason) => s"The credentials are not valid: $reason"
      case Unavailable(reason)        => s"The credentials could not be checked: $reason"
    }
}
