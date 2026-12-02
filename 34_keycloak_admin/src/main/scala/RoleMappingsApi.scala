package dev.coilix.keycloak.admin

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.Role
import dev.coilix.keycloak.admin.model.RoleMappings

/**
 * The roles granted to a user or a group (`.../role-mappings`). Roles are granted and revoked as read from Keycloak, so their
 * ids are right:
 *
 * ```scala
 * shop.roles.get("clerk").flatMap(clerk => shop.users.roles(userId).grantRealm(List(clerk)))
 * ```
 *
 * @param client
 *   sends the calls
 * @param owner
 *   the path of the user or group
 */
case class RoleMappingsApi(client: KeycloakAdminClient, owner: AdminPath) {

  private val mappings: AdminPath = owner / "role-mappings"

  private val realm: AdminPath = mappings / "realm"

  /** The realm and client roles granted directly. */
  def all: EitherT[IO, KeycloakError, RoleMappings] = client.send(AdminRequest.read[RoleMappings](AdminMethod.Get, mappings))

  /** The realm roles granted directly. */
  def realmRoles: EitherT[IO, KeycloakError, List[Role]] = client.send(AdminRequest.read[List[Role]](AdminMethod.Get, realm))

  /** The realm roles granted directly or through composite roles and groups. */
  def effectiveRealmRoles(brief: Boolean = true): EitherT[IO, KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, realm / "composite").brief(brief))

  /** The realm roles that can still be granted. */
  def availableRealmRoles: EitherT[IO, KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, realm / "available"))

  /** Grants the realm roles `roles`. */
  def grantRealm(roles: List[Role]): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, realm).withJson(roles))

  /** Revokes the realm roles `roles`. */
  def revokeRealm(roles: List[Role]): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, realm).withJson(roles))

  /** The roles of the client `clientUuid` granted directly. */
  def clientRoles(clientUuid: ClientUuid): EitherT[IO, KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, clientPath(clientUuid)))

  /** The roles of the client `clientUuid` granted directly or through composite roles and groups. */
  def effectiveClientRoles(clientUuid: ClientUuid, brief: Boolean = true): EitherT[IO, KeycloakError, List[Role]] =
    client.send(
      AdminRequest.read[List[Role]](AdminMethod.Get, clientPath(clientUuid) / "composite").brief(brief)
    )

  /** The roles of the client `clientUuid` that can still be granted. */
  def availableClientRoles(clientUuid: ClientUuid): EitherT[IO, KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, clientPath(clientUuid) / "available"))

  /** Grants the roles `roles` of the client `clientUuid`. */
  def grantClient(clientUuid: ClientUuid, roles: List[Role]): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, clientPath(clientUuid)).withJson(roles))

  /** Revokes the roles `roles` of the client `clientUuid`. */
  def revokeClient(clientUuid: ClientUuid, roles: List[Role]): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, clientPath(clientUuid)).withJson(roles))

  private def clientPath(clientUuid: ClientUuid): AdminPath = mappings / "clients" / ("client-id" -> clientUuid.value)
}
