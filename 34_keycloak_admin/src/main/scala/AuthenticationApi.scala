package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.AuthenticationFlow
import dev.coilix.keycloak.admin.model.AuthenticatorConfig
import dev.coilix.keycloak.admin.model.AuthenticatorConfigInfo
import dev.coilix.keycloak.admin.model.AuthenticatorProvider
import dev.coilix.keycloak.admin.model.ConfigProperty
import dev.coilix.keycloak.admin.model.Execution
import dev.coilix.keycloak.admin.model.ExecutionInfo
import dev.coilix.keycloak.admin.model.NewSubFlow

/**
 * The authentication flows of a realm, their executions and the settings of authenticators (`/admin/realms/{realm}/authentication`).
 * Built-in flows cannot be changed, so a custom flow usually starts as a copy:
 *
 * ```scala
 * auth.copyFlow("browser", "browser with OTP") *> auth.addExecution("browser with OTP", "auth-otp-form")
 * ```
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class AuthenticationApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val root: AdminPath = realm / "authentication"

  private val flows: AdminPath = root / "flows"

  /** The top-level flows. */
  def flowList: EitherIO[KeycloakError, List[AuthenticationFlow]] =
    client.send(AdminRequest.read[List[AuthenticationFlow]](AdminMethod.Get, flows))

  /** Creates `flow` and returns its id; `Conflict` when the alias is taken. */
  def createFlow(flow: AuthenticationFlow): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.create(flows, identity).withJson(flow.copy(id = None, builtIn = false)))

  /** The flow `id`. */
  def flow(id: String): EitherIO[KeycloakError, AuthenticationFlow] =
    client.send(AdminRequest.read[AuthenticationFlow](AdminMethod.Get, flows / ("id" -> id)))

  /** Changes the alias or description of the flow `id`. */
  def updateFlow(id: String, changed: AuthenticationFlow): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, flows / ("id" -> id)).withJson(changed.copy(id = Some(id))))

  /** Deletes the flow `id`; a built-in flow or one bound to the realm or a client is refused. */
  def deleteFlow(id: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, flows / ("id" -> id)))

  /** Copies the flow `alias` with its executions as `newName`. */
  def copyFlow(alias: String, newName: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, flowPath(alias) / "copy").withJson(Map("newName" -> newName)))

  /** The executions of the flow `alias` and its subflows, in order. */
  def executions(alias: String): EitherIO[KeycloakError, List[ExecutionInfo]] =
    client.send(AdminRequest.read[List[ExecutionInfo]](AdminMethod.Get, flowPath(alias) / "executions"))

  /** Changes an execution of the flow `alias`, usually its requirement, from an `ExecutionInfo` read with [[executions]]. */
  def updateExecution(alias: String, execution: ExecutionInfo): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, flowPath(alias) / "executions").withJson(execution))

  /** Adds the authenticator `provider`, such as `auth-otp-form`, at the end of the flow `alias` and returns its id. */
  def addExecution(alias: String, provider: String): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.create(flowPath(alias) / "executions" / "execution", identity).withJson(Map("provider" -> provider)))

  /** Adds `subFlow` at the end of the flow `alias` and returns the id of the new flow, which its execution names as `flowId`. */
  def addSubFlow(alias: String, subFlow: NewSubFlow): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.create(flowPath(alias) / "executions" / "flow", identity).withJson(subFlow))

  /** Creates `execution` in the flow it names as `parentFlow` and returns its id. */
  def createExecution(execution: Execution): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.create(root / "executions", identity).withJson(execution.copy(id = None)))

  /** The execution `id`. */
  def execution(id: String): EitherIO[KeycloakError, Execution] =
    client.send(AdminRequest.read[Execution](AdminMethod.Get, executionPath(id)))

  /** Deletes the execution `id`. */
  def deleteExecution(id: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, executionPath(id)))

  /** Moves the execution `id` one place up among its siblings. */
  def raiseExecution(id: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, executionPath(id) / "raise-priority"))

  /** Moves the execution `id` one place down among its siblings. */
  def lowerExecution(id: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, executionPath(id) / "lower-priority"))

  /** Gives the execution `id` the settings `config` and returns their id. */
  def configureExecution(id: String, config: AuthenticatorConfig): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.create(executionPath(id) / "config", identity).withJson(config.copy(id = None)))

  /** Creates the authenticator settings `config` and returns their id. */
  def createConfig(config: AuthenticatorConfig): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.create(root / "config", identity).withJson(config.copy(id = None)))

  /** The authenticator settings `id`. */
  def config(id: String): EitherIO[KeycloakError, AuthenticatorConfig] =
    client.send(AdminRequest.read[AuthenticatorConfig](AdminMethod.Get, configPath(id)))

  /** Replaces the authenticator settings `id`. */
  def updateConfig(id: String, config: AuthenticatorConfig): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, configPath(id)).withJson(config.copy(id = Some(id))))

  /** Deletes the authenticator settings `id`. */
  def deleteConfig(id: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, configPath(id)))

  /** The settings the authenticator `providerId` accepts. */
  def configDescription(providerId: String): EitherIO[KeycloakError, AuthenticatorConfigInfo] =
    client.send(AdminRequest.read[AuthenticatorConfigInfo](
      AdminMethod.Get,
      root / "config-description" / ("providerId" -> providerId)
    ))

  /** The settings each client authenticator accepts per client, by authenticator id. */
  def perClientConfigDescription: EitherIO[KeycloakError, Map[String, List[ConfigProperty]]] =
    client.send(AdminRequest.read[Map[String, List[ConfigProperty]]](AdminMethod.Get, root / "per-client-config-description"))

  /** The authenticators flows can use. */
  def authenticatorProviders: EitherIO[KeycloakError, List[AuthenticatorProvider]] = providers("authenticator-providers")

  /** The authenticators of clients, such as `client-secret` and `client-jwt`. */
  def clientAuthenticatorProviders: EitherIO[KeycloakError, List[AuthenticatorProvider]] =
    providers("client-authenticator-providers")

  /** The forms a `form-flow` can use. */
  def formProviders: EitherIO[KeycloakError, List[AuthenticatorProvider]] = providers("form-providers")

  /** The actions of forms, such as the recaptcha of the registration. */
  def formActionProviders: EitherIO[KeycloakError, List[AuthenticatorProvider]] = providers("form-action-providers")

  private def providers(kind: String): EitherIO[KeycloakError, List[AuthenticatorProvider]] =
    client.send(AdminRequest.read[List[AuthenticatorProvider]](AdminMethod.Get, root / kind))

  private def flowPath(alias: String): AdminPath = flows / ("flowAlias" -> alias)

  private def executionPath(id: String): AdminPath = root / "executions" / ("executionId" -> id)

  private def configPath(id: String): AdminPath = root / "config" / ("id" -> id)
}
