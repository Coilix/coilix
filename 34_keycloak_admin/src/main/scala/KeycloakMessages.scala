package dev.coilix.keycloak.admin

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of [[dev.coilix.keycloak.admin.KeycloakError]], with keys under `coilix.keycloak`. */
@Registered
object KeycloakMessages extends MessageCatalog("coilix.keycloak") {

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.Unreachable]]. */
  val unreachable: MessageTemplate[KeycloakError.Unreachable] =
    MessageTemplate[KeycloakError.Unreachable]("Keycloak did not answer %s: %s")(_.operation.toString, _.reason)

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.Rejected]]. */
  val rejected: MessageTemplate[KeycloakError.Rejected] =
    MessageTemplate[KeycloakError.Rejected]("%s was not sent: %s")(_.operation.toString, _.reason)

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.SignInRefused]]. */
  val signInRefused: MessageTemplate[KeycloakError.SignInRefused] =
    MessageTemplate[KeycloakError.SignInRefused]("Keycloak refused to sign in client %s (%s): %s")(
      _.client,
      _.status.toString,
      _.problem.describe("refused")
    )

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.Unauthorized]]. */
  val unauthorized: MessageTemplate[KeycloakError.Unauthorized] =
    MessageTemplate[KeycloakError.Unauthorized]("Keycloak answered %s with 401: %s")(
      _.operation.toString,
      _.problem.describe("status 401")
    )

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.Forbidden]]. */
  val forbidden: MessageTemplate[KeycloakError.Forbidden] =
    MessageTemplate[KeycloakError.Forbidden]("Keycloak answered %s with 403: %s")(
      _.operation.toString,
      _.problem.describe("status 403")
    )

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.NotFound]]. */
  val notFound: MessageTemplate[KeycloakError.NotFound] =
    MessageTemplate[KeycloakError.NotFound]("Keycloak answered %s with 404: %s")(
      _.operation.toString,
      _.problem.describe("status 404")
    )

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.Conflict]]. */
  val conflict: MessageTemplate[KeycloakError.Conflict] =
    MessageTemplate[KeycloakError.Conflict]("Keycloak answered %s with 409: %s")(
      _.operation.toString,
      _.problem.describe("status 409")
    )

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.Invalid]]. */
  val invalid: MessageTemplate[KeycloakError.Invalid] =
    MessageTemplate[KeycloakError.Invalid]("Keycloak answered %s with 400: %s")(
      _.operation.toString,
      _.problem.describe("status 400")
    )

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.ServerFailure]]. */
  val serverFailure: MessageTemplate[KeycloakError.ServerFailure] =
    MessageTemplate[KeycloakError.ServerFailure]("Keycloak answered %s with %s: %s")(
      _.operation.toString,
      _.status.toString,
      error => error.problem.describe(s"status ${error.status}")
    )

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.UnexpectedStatus]]. */
  val unexpectedStatus: MessageTemplate[KeycloakError.UnexpectedStatus] =
    MessageTemplate[KeycloakError.UnexpectedStatus]("Keycloak answered %s with %s: %s")(
      _.operation.toString,
      _.status.toString,
      error => error.problem.describe(s"status ${error.status}")
    )

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.Unreadable]]. */
  val unreadable: MessageTemplate[KeycloakError.Unreadable] =
    MessageTemplate[KeycloakError.Unreadable]("The answer to %s cannot be read: %s")(_.operation.toString, _.reason)

  /** The message of [[dev.coilix.keycloak.admin.KeycloakError.CreatedWithoutId]]. */
  val createdWithoutId: MessageTemplate[KeycloakError.CreatedWithoutId] =
    MessageTemplate[KeycloakError.CreatedWithoutId](
      "Keycloak created the resource of %s but its id cannot be read from Location %s"
    )(_.operation.toString, _.location.getOrElse("(none)"))
}
