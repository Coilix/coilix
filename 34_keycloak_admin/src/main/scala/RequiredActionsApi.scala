package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.config.enums.EnumResolver
import dev.coilix.keycloak.admin.model.AuthenticatorConfigInfo
import dev.coilix.keycloak.admin.model.RequiredAction
import dev.coilix.keycloak.admin.model.RequiredActionAlias
import dev.coilix.keycloak.admin.model.RequiredActionConfig
import dev.coilix.keycloak.admin.model.UnregisteredAction

/**
 * The required actions of a realm, such as `UPDATE_PASSWORD` or `CONFIGURE_TOTP` (`/admin/realms/{realm}/authentication/required-actions`).
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class RequiredActionsApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val root: AdminPath = realm / "authentication"

  private val actions: AdminPath = root / "required-actions"

  /** The registered required actions, in their order. */
  def list: EitherIO[KeycloakError, List[RequiredAction]] =
    client.send(AdminRequest.read[List[RequiredAction]](AdminMethod.Get, actions))

  /** The required action `alias`. */
  def get(alias: RequiredActionAlias): EitherIO[KeycloakError, RequiredAction] =
    client.send(AdminRequest.read[RequiredAction](AdminMethod.Get, action(alias)))

  /** Changes the required action `alias`, such as whether it is enabled or a default action. */
  def update(alias: RequiredActionAlias, changed: RequiredAction): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, action(alias)).withJson(changed.copy(alias = alias)))

  /** Removes the required action `alias` from the realm. */
  def delete(alias: RequiredActionAlias): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, action(alias)))

  /** The required actions Keycloak provides that the realm has not registered. */
  def unregistered: EitherIO[KeycloakError, List[UnregisteredAction]] =
    client.send(AdminRequest.read[List[UnregisteredAction]](AdminMethod.Get, root / "unregistered-required-actions"))

  /** Registers the required action `providerId` as `name`. */
  def register(providerId: RequiredActionAlias, name: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(
      AdminMethod.Post,
      root / "register-required-action"
    ).withJson(Map("providerId" -> EnumResolver.nameOf(providerId), "name" -> name)))

  /** Moves the required action `alias` one place up. */
  def raise(alias: RequiredActionAlias): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, action(alias) / "raise-priority"))

  /** Moves the required action `alias` one place down. */
  def lower(alias: RequiredActionAlias): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, action(alias) / "lower-priority"))

  /** The settings of the required action `alias`. */
  def config(alias: RequiredActionAlias): EitherIO[KeycloakError, RequiredActionConfig] =
    client.send(AdminRequest.read[RequiredActionConfig](AdminMethod.Get, action(alias) / "config"))

  /** Replaces the settings of the required action `alias`. */
  def updateConfig(alias: RequiredActionAlias, config: RequiredActionConfig): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, action(alias) / "config").withJson(config))

  /** Removes the settings of the required action `alias`, so it uses its defaults. */
  def deleteConfig(alias: RequiredActionAlias): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, action(alias) / "config"))

  /** The settings the required action `alias` accepts. */
  def configDescription(alias: RequiredActionAlias): EitherIO[KeycloakError, AuthenticatorConfigInfo] =
    client.send(AdminRequest.read[AuthenticatorConfigInfo](AdminMethod.Get, action(alias) / "config-description"))

  private def action(alias: RequiredActionAlias): AdminPath = actions / ("alias" -> EnumResolver.nameOf(alias))
}
