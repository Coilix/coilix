package dev.coilix.keycloak.admin

import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.Group
import dev.coilix.keycloak.admin.model.ManagementPermissions
import dev.coilix.keycloak.admin.model.NewRole
import dev.coilix.keycloak.admin.model.Role
import dev.coilix.keycloak.admin.model.RoleChange
import dev.coilix.keycloak.admin.model.User

/**
 * The roles of a realm (`/admin/realms/{realm}/roles`) or of a client (`/admin/realms/{realm}/clients/{client-uuid}/roles`),
 * by name. Both have the same operations, so one service serves them.
 *
 * @param client
 *   sends the calls
 * @param roles
 *   the path of the roles
 */
case class RolesApi(client: KeycloakAdminClient, roles: AdminPath) {

  /** The roles whose name contains `search`, one page. */
  def list(search: Option[String] = None, page: Page = Page(), brief: Boolean = true): EitherIO[KeycloakError, List[Role]] =
    client.send(
      AdminRequest.read[List[Role]](AdminMethod.Get, roles).search(search).brief(brief).paged(page)
    )

  /** Creates `role`; `Conflict` when the name is taken. */
  def create(role: NewRole): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, roles).withJson(role))

  /** The role `name`. */
  def get(name: String): EitherIO[KeycloakError, Role] = client.send(AdminRequest.read[Role](AdminMethod.Get, role(name)))

  /** The roles `names`, read one by one; `NotFound` for the first that does not exist. */
  def getAll(names: List[String]): EitherIO[KeycloakError, List[Role]] = names.traverse(get)

  /** Changes the role `name`. */
  def update(name: String, change: RoleChange): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, role(name)).withJson(change))

  /** Deletes the role `name`. */
  def delete(name: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, role(name)))

  /** The roles the composite role `name` contains. */
  def composites(name: String): EitherIO[KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, role(name) / "composites"))

  /** The realm roles the composite role `name` contains. */
  def realmComposites(name: String): EitherIO[KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, role(name) / "composites" / "realm"))

  /** The roles of the client `clientUuid` the composite role `name` contains. */
  def clientComposites(name: String, clientUuid: ClientUuid): EitherIO[KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](
      AdminMethod.Get,
      role(name) / "composites" / "clients" / ("client-uuid" -> clientUuid.value)
    ))

  /** Adds `contained` to the role `name`, which becomes composite. */
  def addComposites(name: String, contained: List[Role]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, role(name) / "composites").withJson(contained))

  /** Removes `contained` from the composite role `name`. */
  def removeComposites(name: String, contained: List[Role]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, role(name) / "composites").withJson(contained))

  /** The users granted the role `name` directly, one page. */
  def users(name: String, page: Page = Page(), brief: Boolean = true): EitherIO[KeycloakError, List[User]] =
    client.send(AdminRequest.read[List[User]](AdminMethod.Get, role(name) / "users").brief(brief).paged(page))

  /** The groups granted the role `name` directly, one page. */
  def groups(name: String, page: Page = Page(), brief: Boolean = true): EitherIO[KeycloakError, List[Group]] =
    client.send(AdminRequest.read[List[Group]](AdminMethod.Get, role(name) / "groups").brief(brief).paged(page))

  /** Whether fine-grained admin permissions manage the role `name`. */
  def managementPermissions(name: String): EitherIO[KeycloakError, ManagementPermissions] =
    client.send(AdminRequest.read[ManagementPermissions](AdminMethod.Get, role(name) / "management" / "permissions"))

  /** Turns fine-grained admin permissions of the role `name` on or off and returns them. */
  def manage(name: String, enabled: Boolean): EitherIO[KeycloakError, ManagementPermissions] =
    client.send(
      AdminRequest.read[ManagementPermissions](
        AdminMethod.Put,
        role(name) / "management" / "permissions"
      ).withJson(ManagementPermissions(enabled))
    )

  private def role(name: String): AdminPath = roles / ("role-name" -> name)
}
