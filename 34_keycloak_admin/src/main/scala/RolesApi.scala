package dev.coilix.keycloak.admin

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.Group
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
  def list(search: Option[String] = None, page: Page = Page(), brief: Boolean = true): EitherT[IO, KeycloakError, List[Role]] =
    client.send(
      AdminRequest.read[List[Role]](AdminMethod.Get, roles).search(search).brief(brief).paged(page)
    )

  /** Creates `role`; `Conflict` when the name is taken. */
  def create(role: NewRole): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, roles).withJson(role))

  /** The role `name`. */
  def get(name: String): EitherT[IO, KeycloakError, Role] = client.send(AdminRequest.read[Role](AdminMethod.Get, role(name)))

  /** The roles `names`, read one by one; `NotFound` for the first that does not exist. */
  def getAll(names: List[String]): EitherT[IO, KeycloakError, List[Role]] = names.traverse(get)

  /** Changes the role `name`. */
  def update(name: String, change: RoleChange): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, role(name)).withJson(change))

  /** Deletes the role `name`. */
  def delete(name: String): EitherT[IO, KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, role(name)))

  /** The roles the composite role `name` contains. */
  def composites(name: String): EitherT[IO, KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, role(name) / "composites"))

  /** The realm roles the composite role `name` contains. */
  def realmComposites(name: String): EitherT[IO, KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, role(name) / "composites" / "realm"))

  /** The roles of the client `clientUuid` the composite role `name` contains. */
  def clientComposites(name: String, clientUuid: ClientUuid): EitherT[IO, KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](
      AdminMethod.Get,
      role(name) / "composites" / "clients" / ("client-uuid" -> clientUuid.value)
    ))

  /** Adds `contained` to the role `name`, which becomes composite. */
  def addComposites(name: String, contained: List[Role]): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, role(name) / "composites").withJson(contained))

  /** Removes `contained` from the composite role `name`. */
  def removeComposites(name: String, contained: List[Role]): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, role(name) / "composites").withJson(contained))

  /** The users granted the role `name` directly, one page. */
  def users(name: String, page: Page = Page(), brief: Boolean = true): EitherT[IO, KeycloakError, List[User]] =
    client.send(AdminRequest.read[List[User]](AdminMethod.Get, role(name) / "users").brief(brief).paged(page))

  /** The groups granted the role `name` directly, one page. */
  def groups(name: String, page: Page = Page(), brief: Boolean = true): EitherT[IO, KeycloakError, List[Group]] =
    client.send(AdminRequest.read[List[Group]](AdminMethod.Get, role(name) / "groups").brief(brief).paged(page))

  private def role(name: String): AdminPath = roles / ("role-name" -> name)
}
