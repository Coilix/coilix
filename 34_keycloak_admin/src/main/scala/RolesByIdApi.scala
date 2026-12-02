package dev.coilix.keycloak.admin

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.keycloak.admin.model.Role
import dev.coilix.keycloak.admin.model.RoleChange
import dev.coilix.keycloak.admin.model.RoleId

/**
 * Realm and client roles by their ids (`/admin/realms/{realm}/roles-by-id`).
 *
 * @param client
 *   sends the calls
 * @param roles
 *   the path of the roles by id
 */
case class RolesByIdApi(client: KeycloakAdminClient, roles: AdminPath) {

  /** The role `id`. */
  def get(id: RoleId): EitherT[IO, KeycloakError, Role] = client.send(AdminRequest.read[Role](AdminMethod.Get, role(id)))

  /** Changes the role `id`. */
  def update(id: RoleId, change: RoleChange): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, role(id)).withJson(change))

  /** Deletes the role `id`. */
  def delete(id: RoleId): EitherT[IO, KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, role(id)))

  /** The roles the composite role `id` contains whose name contains `search`, one page. */
  def composites(id: RoleId, search: Option[String] = None, page: Page = Page()): EitherT[IO, KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, role(id) / "composites").search(search).paged(page))

  /** Adds `contained` to the role `id`, which becomes composite. */
  def addComposites(id: RoleId, contained: List[Role]): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, role(id) / "composites").withJson(contained))

  /** Removes `contained` from the composite role `id`. */
  def removeComposites(id: RoleId, contained: List[Role]): EitherT[IO, KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, role(id) / "composites").withJson(contained))

  private def role(id: RoleId): AdminPath = roles / ("role-id" -> id.value)
}
