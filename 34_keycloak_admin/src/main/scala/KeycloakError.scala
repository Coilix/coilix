package dev.coilix.keycloak.admin

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/**
 * Why an Admin API call failed. Each case has a message `code` with `arguments` for translation, as the errors of Coilix do,
 * and names the [[dev.coilix.keycloak.admin.AdminOperation]] instead of the path, so no value of the request is repeated.
 *
 * ```scala
 * users.create(newUser).value.flatMap {
 *   case Left(KeycloakError.Conflict(_, problem)) => logF.info(s"Already registered: ${problem.describe("conflict")}")
 *   case Left(error)                              => IO.raiseError(error.exception)
 *   case Right(id)                                => welcome(id)
 * }
 * ```
 */
enum KeycloakError extends Translatable {

  /** No answer came back: the connection failed or timed out. Repeating the call may succeed. */
  case Unreachable(operation: AdminOperation, reason: String)

  /** The client refused to send the request, such as for an empty or `..` path value. Nothing reached Keycloak. */
  case Rejected(operation: AdminOperation, reason: String)

  /** The token endpoint refused to sign the client in, for example for a wrong secret. */
  case SignInRefused(client: String, status: Int, problem: KeycloakProblem)

  /** `401`, also after one retry with a new token. */
  case Unauthorized(operation: AdminOperation, problem: KeycloakProblem)

  /** `403`: the signed-in client lacks a role of `realm-management` for the call. */
  case Forbidden(operation: AdminOperation, problem: KeycloakProblem)

  /** `404`: the realm or the resource does not exist. */
  case NotFound(operation: AdminOperation, problem: KeycloakProblem)

  /** `409`: a resource with the same unique value exists, such as the user name or e-mail of a user. */
  case Conflict(operation: AdminOperation, problem: KeycloakProblem)

  /** `400`: Keycloak refused the request, often with the refused fields. */
  case Invalid(operation: AdminOperation, problem: KeycloakProblem)

  /** `5xx` from Keycloak or a proxy before it. Repeating the call may succeed. */
  case ServerFailure(operation: AdminOperation, status: Int, problem: KeycloakProblem)

  /** Any other status that is not a success. */
  case UnexpectedStatus(operation: AdminOperation, status: Int, problem: KeycloakProblem)

  /** A successful answer that cannot be read as the expected type. */
  case Unreadable(operation: AdminOperation, reason: String)

  /** Keycloak created the resource but its id cannot be read from `Location`; the resource exists, so repeating fails. */
  case CreatedWithoutId(operation: AdminOperation, location: Option[String])

  /** The key of the message, such as `coilix.keycloak.not.found`. */
  def code: String = text.key

  /**
   * The values of the message by the name of their placeholder: the `operation`, the `status` of an answer when the code does
   * not tell it, and what Keycloak said as `problem` or what went wrong as `reason`.
   */
  def arguments: Map[String, String] = text.arguments

  /** The message in English, for logs. */
  def message: String = text.default

  /** The message of this error from [[dev.coilix.keycloak.admin.KeycloakMessages]]. */
  override def text: Message =
    this match {
      case error: Unreachable      => KeycloakMessages.unreachable(error)
      case error: Rejected         => KeycloakMessages.rejected(error)
      case error: SignInRefused    => KeycloakMessages.signInRefused(error)
      case error: Unauthorized     => KeycloakMessages.unauthorized(error)
      case error: Forbidden        => KeycloakMessages.forbidden(error)
      case error: NotFound         => KeycloakMessages.notFound(error)
      case error: Conflict         => KeycloakMessages.conflict(error)
      case error: Invalid          => KeycloakMessages.invalid(error)
      case error: ServerFailure    => KeycloakMessages.serverFailure(error)
      case error: UnexpectedStatus => KeycloakMessages.unexpectedStatus(error)
      case error: Unreadable       => KeycloakMessages.unreadable(error)
      case error: CreatedWithoutId => KeycloakMessages.createdWithoutId(error)
    }

  /** Whether repeating the same call may succeed: the server failed or did not answer. */
  def retryable: Boolean =
    this match {
      case _: Unreachable | _: ServerFailure => true
      case _                                 => false
    }

  /** This error as an exception, for a caller that decides to fail instead of handling it. */
  def exception: KeycloakException = KeycloakException(this)
}
