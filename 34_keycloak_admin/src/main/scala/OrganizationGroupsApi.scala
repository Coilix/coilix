package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.Group
import dev.coilix.keycloak.admin.model.GroupChange
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.Member
import dev.coilix.keycloak.admin.model.NewGroup
import dev.coilix.keycloak.admin.model.UserId

/**
 * The groups of an organization (`.../organizations/{org-id}/groups`): a tree apart from the groups of the realm, whose members
 * are members of the organization.
 *
 * @param client
 *   sends the calls
 * @param organization
 *   the path of the organization
 */
case class OrganizationGroupsApi(client: KeycloakAdminClient, organization: AdminPath) {

  private val groups: AdminPath = organization / "groups"

  /** The top groups that match `query`, one page. */
  def list(query: GroupQuery = GroupQuery(), page: Page = Page()): EitherIO[KeycloakError, List[Group]] =
    client.send(AdminRequest.read[List[Group]](AdminMethod.Get, groups).withQuery(query.parameters*).paged(page))

  /** Creates the top group `group` and returns its id; `Conflict` when a group has the name. */
  def create(group: NewGroup): EitherIO[KeycloakError, GroupId] =
    client.send(AdminRequest.create(groups, GroupId(_)).withJson(group))

  /** The group `id`. */
  def get(id: GroupId): EitherIO[KeycloakError, Group] = client.send(AdminRequest.read[Group](AdminMethod.Get, group(id)))

  /** The group with the path `path` in the organization, such as `/engineering/backend`. */
  def byPath(path: String): EitherIO[KeycloakError, Group] =
    client.send(AdminRequest.read[Group](
      AdminMethod.Get,
      path.split('/').filter(_.nonEmpty).foldLeft(groups / "group-by-path")((path, segment) => path / ("path" -> segment))
    ))

  /** Changes the group `id`. */
  def update(id: GroupId, change: GroupChange): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, group(id)).withJson(change))

  /** Deletes the group `id` with its subgroups. */
  def delete(id: GroupId): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, group(id)))

  /** The direct subgroups of the group `id` that match `query`, one page. */
  def children(id: GroupId, query: GroupQuery = GroupQuery(), page: Page = Page()): EitherIO[KeycloakError, List[Group]] =
    client.send(AdminRequest.read[List[Group]](AdminMethod.Get, group(id) / "children").withQuery(query.parameters*).paged(page))

  /** Creates `child` under the group `parent` and returns its id. */
  def createChild(parent: GroupId, child: NewGroup): EitherIO[KeycloakError, GroupId] =
    client.send(AdminRequest.create(group(parent) / "children", GroupId(_)).withJson(child))

  /** The members of the group `id`, one page. */
  def members(id: GroupId, page: Page = Page(), brief: Boolean = true): EitherIO[KeycloakError, List[Member]] =
    client.send(AdminRequest.read[List[Member]](AdminMethod.Get, group(id) / "members").brief(brief).paged(page))

  /** Adds the member `user` of the organization to the group `id`. */
  def addMember(id: GroupId, user: UserId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, memberPath(id, user)))

  /** Removes the member `user` from the group `id`. */
  def removeMember(id: GroupId, user: UserId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, memberPath(id, user)))

  /** The roles granted to the group `id`, which its members inherit. */
  def roles(id: GroupId): RoleMappingsApi = RoleMappingsApi.roles(client, group(id))

  private def group(id: GroupId): AdminPath = groups / ("group-id" -> id.value)

  private def memberPath(id: GroupId, user: UserId): AdminPath = group(id) / "members" / ("userId" -> user.value)
}
