package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.Role
import dev.coilix.keycloak.admin.model.RoleMappings

/**
 * The roles granted to a user or a group (`.../role-mappings`), or the roles a client or client scope may put into tokens
 * (`.../scope-mappings`); both have the same operations. Roles are granted and revoked as read from Keycloak, so their ids are
 * right:
 *
 * ```scala
 * shop.roles.get("clerk").flatMap(clerk => shop.users.roles(userId).grantRealm(List(clerk)))
 * ```
 *
 * @param client
 *   sends the calls
 * @param mappings
 *   the path of the mappings, such as `.../users/{user-id}/role-mappings`
 * @param clientParameter
 *   the name of the client parameter in the path template of the Admin API
 */
case class RoleMappingsApi(client: KeycloakAdminClient, mappings: AdminPath, clientParameter: String) {

  private val realm: AdminPath = mappings / "realm"

  /** The realm and client roles granted directly. */
  def all: EitherIO[KeycloakError, RoleMappings] = client.send(AdminRequest.read[RoleMappings](AdminMethod.Get, mappings))

  /** The realm roles granted directly. */
  def realmRoles: EitherIO[KeycloakError, List[Role]] = client.send(AdminRequest.read[List[Role]](AdminMethod.Get, realm))

  /** The realm roles granted directly or through composite roles and groups. */
  def effectiveRealmRoles(brief: Boolean = true): EitherIO[KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, realm / "composite").brief(brief))

  /** The realm roles that can still be granted. */
  def availableRealmRoles: EitherIO[KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, realm / "available"))

  /** Grants the realm roles `roles`. */
  def grantRealm(roles: List[Role]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, realm).withJson(roles))

  /** Revokes the realm roles `roles`. */
  def revokeRealm(roles: List[Role]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, realm).withJson(roles))

  /** The roles of the client `clientUuid` granted directly. */
  def clientRoles(clientUuid: ClientUuid): EitherIO[KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, clientPath(clientUuid)))

  /** The roles of the client `clientUuid` granted directly or through composite roles and groups. */
  def effectiveClientRoles(clientUuid: ClientUuid, brief: Boolean = true): EitherIO[KeycloakError, List[Role]] =
    client.send(
      AdminRequest.read[List[Role]](AdminMethod.Get, clientPath(clientUuid) / "composite").brief(brief)
    )

  /** The roles of the client `clientUuid` that can still be granted. */
  def availableClientRoles(clientUuid: ClientUuid): EitherIO[KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, clientPath(clientUuid) / "available"))

  /** Grants the roles `roles` of the client `clientUuid`. */
  def grantClient(clientUuid: ClientUuid, roles: List[Role]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, clientPath(clientUuid)).withJson(roles))

  /** Revokes the roles `roles` of the client `clientUuid`. */
  def revokeClient(clientUuid: ClientUuid, roles: List[Role]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, clientPath(clientUuid)).withJson(roles))

  private def clientPath(clientUuid: ClientUuid): AdminPath = mappings / "clients" / (clientParameter -> clientUuid.value)
}

/** The mappings of users and groups and of clients and client scopes. */
object RoleMappingsApi {

  /** The roles granted to the user or group at `owner`. */
  def roles(client: KeycloakAdminClient, owner: AdminPath): RoleMappingsApi =
    RoleMappingsApi(client, owner / "role-mappings", "client-id")

  /** The roles the client or client scope at `owner` may put into tokens. */
  def scopes(client: KeycloakAdminClient, owner: AdminPath): RoleMappingsApi =
    RoleMappingsApi(client, owner / "scope-mappings", "client")
}
