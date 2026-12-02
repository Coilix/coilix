package dev.coilix.keycloak.admin

import dev.coilix.keycloak.admin.model.ClientUuid

/**
 * The services of one realm.
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the name of the realm
 */
case class RealmApi(client: KeycloakAdminClient, realm: String) {

  /** `/admin/realms/{realm}`. */
  def path: AdminPath = AdminPath.realm(realm)

  /** The users of the realm. */
  def users: UsersApi = UsersApi(client, path)

  /** The realm roles. */
  def roles: RolesApi = RolesApi(client, path / "roles")

  /** The roles of the client with the internal id `clientUuid`. */
  def clientRoles(clientUuid: ClientUuid): RolesApi =
    RolesApi(client, path / "clients" / ("client-uuid" -> clientUuid.value) / "roles")

  /** The realm and client roles by their ids. */
  def rolesById: RolesByIdApi = RolesByIdApi(client, path / "roles-by-id")
}
