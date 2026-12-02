package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.Group
import dev.coilix.keycloak.admin.model.GroupChange
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.ManagementPermissions
import dev.coilix.keycloak.admin.model.NewGroup
import dev.coilix.keycloak.admin.model.User
import io.circe.Json

/**
 * The groups of a realm (`/admin/realms/{realm}/groups`).
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class GroupsApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val groups: AdminPath = realm / "groups"

  /** The top groups that match `query`, one page. */
  def list(query: GroupQuery = GroupQuery(), page: Page = Page()): EitherIO[KeycloakError, List[Group]] =
    client.send(AdminRequest.read[List[Group]](AdminMethod.Get, groups).withQuery(query.parameters*).paged(page))

  /** How many groups have a name with `search`, only top groups when `top`. */
  def count(search: Option[String] = None, top: Boolean = false): EitherIO[KeycloakError, Long] =
    client
      .send(AdminRequest.read[Map[String, Long]](AdminMethod.Get, groups / "count").search(search).withQuery("top" ->
        Option.when(top)("true")))
      .map(_.getOrElse("count", 0L))

  /** Creates the top group `group` and returns its id; `Conflict` when a top group has the name. */
  def create(group: NewGroup): EitherIO[KeycloakError, GroupId] =
    client.send(AdminRequest.create(groups, GroupId(_)).withJson(group))

  /** The group `id`. */
  def get(id: GroupId): EitherIO[KeycloakError, Group] = client.send(AdminRequest.read[Group](AdminMethod.Get, group(id)))

  /** The group with the path `path`, such as `/staff/parts`. */
  def byPath(path: String): EitherIO[KeycloakError, Group] =
    client.send(AdminRequest.read[Group](
      AdminMethod.Get,
      path.split('/').filter(_.nonEmpty).foldLeft(realm / "group-by-path")((path, segment) => path / ("path" -> segment))
    ))

  /** Changes the group `id`. */
  def update(id: GroupId, change: GroupChange): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, group(id)).withJson(change))

  /** Deletes the group `id` with its subgroups. */
  def delete(id: GroupId): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, group(id)))

  /** The direct subgroups of the group `id` that match `query`, one page. */
  def children(id: GroupId, query: GroupQuery = GroupQuery(), page: Page = Page()): EitherIO[KeycloakError, List[Group]] =
    client.send(AdminRequest.read[List[Group]](AdminMethod.Get, group(id) / "children").withQuery(query.parameters*).paged(page))

  /** Creates `child` under the group `parent` and returns its id; `Conflict` when a sibling has the name. */
  def createChild(parent: GroupId, child: NewGroup): EitherIO[KeycloakError, GroupId] =
    client.send(AdminRequest.create(group(parent) / "children", GroupId(_)).withJson(child))

  /** Moves the existing group `id` with its subgroups under the group `parent`. */
  def move(id: GroupId, parent: GroupId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, group(parent) / "children").withJson(Json.obj("id" ->
      Json.fromString(id.value))))

  /** The direct members of the group `id`, one page. */
  def members(id: GroupId, page: Page = Page(), brief: Boolean = true): EitherIO[KeycloakError, List[User]] =
    client.send(AdminRequest.read[List[User]](AdminMethod.Get, group(id) / "members").brief(brief).paged(page))

  /** The roles granted to the group `id`, which its members inherit. */
  def roles(id: GroupId): RoleMappingsApi = RoleMappingsApi.roles(client, group(id))

  /** Whether fine-grained admin permissions manage the group `id`. */
  def managementPermissions(id: GroupId): EitherIO[KeycloakError, ManagementPermissions] =
    client.send(AdminRequest.read[ManagementPermissions](AdminMethod.Get, group(id) / "management" / "permissions"))

  /** Turns fine-grained admin permissions of the group `id` on or off and returns them. */
  def manage(id: GroupId, enabled: Boolean): EitherIO[KeycloakError, ManagementPermissions] =
    client.send(
      AdminRequest.read[ManagementPermissions](
        AdminMethod.Put,
        group(id) / "management" / "permissions"
      ).withJson(ManagementPermissions(enabled))
    )

  private def group(id: GroupId): AdminPath = groups / ("group-id" -> id.value)
}
