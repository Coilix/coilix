package dev.coilix.keycloak.admin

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
enum KeycloakError {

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

  /** The key of the message, such as `keycloak.not-found`. */
  def code: String =
    this match {
      case _: Unreachable      => "keycloak.unreachable"
      case _: Rejected         => "keycloak.rejected"
      case _: SignInRefused    => "keycloak.sign-in-refused"
      case _: Unauthorized     => "keycloak.unauthorized"
      case _: Forbidden        => "keycloak.forbidden"
      case _: NotFound         => "keycloak.not-found"
      case _: Conflict         => "keycloak.conflict"
      case _: Invalid          => "keycloak.invalid"
      case _: ServerFailure    => "keycloak.server-failure"
      case _: UnexpectedStatus => "keycloak.unexpected-status"
      case _: Unreadable       => "keycloak.unreadable"
      case _: CreatedWithoutId => "keycloak.created-without-id"
    }

  /** The values of the message: the operation, the status and what Keycloak or the client said. */
  def arguments: Map[String, String] =
    this match {
      case Unreachable(operation, reason)               => Map("operation" -> operation.toString, "reason" -> reason)
      case Rejected(operation, reason)                  => Map("operation" -> operation.toString, "reason" -> reason)
      case SignInRefused(client, status, problem)       =>
        Map("client" -> client, "status" -> status.toString, "reason" -> problem.describe("refused"))
      case Unauthorized(operation, problem)             => answered(operation, 401, problem)
      case Forbidden(operation, problem)                => answered(operation, 403, problem)
      case NotFound(operation, problem)                 => answered(operation, 404, problem)
      case Conflict(operation, problem)                 => answered(operation, 409, problem)
      case Invalid(operation, problem)                  => answered(operation, 400, problem)
      case ServerFailure(operation, status, problem)    => answered(operation, status, problem)
      case UnexpectedStatus(operation, status, problem) => answered(operation, status, problem)
      case Unreadable(operation, reason)                => Map("operation" -> operation.toString, "reason" -> reason)
      case CreatedWithoutId(operation, location)        => Map("operation" -> operation.toString, "location" -> location.getOrElse("none"))
    }

  /** The message in English, for logs. */
  def message: String =
    this match {
      case Unreachable(operation, reason)        => s"Keycloak did not answer $operation: $reason"
      case Rejected(operation, reason)           => s"$operation was not sent: $reason"
      case SignInRefused(client, status, p)      => s"Keycloak refused to sign in client $client ($status): ${p.describe("refused")}"
      case CreatedWithoutId(operation, location) =>
        s"Keycloak created the resource of $operation but its id cannot be read from Location ${location.getOrElse("(none)")}"
      case Unreadable(operation, reason)         => s"The answer to $operation cannot be read: $reason"
      case _                                     =>
        s"Keycloak answered ${arguments.getOrElse("operation", "")} with ${arguments.getOrElse("status", "")}: ${arguments.getOrElse("reason", "")}"
    }

  /** Whether repeating the same call may succeed: the server failed or did not answer. */
  def retryable: Boolean =
    this match {
      case _: Unreachable | _: ServerFailure => true
      case _                                 => false
    }

  /** This error as an exception, for a caller that decides to fail instead of handling it. */
  def exception: KeycloakException = KeycloakException(this)

  private def answered(operation: AdminOperation, status: Int, problem: KeycloakProblem): Map[String, String] =
    Map("operation" -> operation.toString, "status" -> status.toString, "reason" -> problem.describe(s"status $status"))
}
