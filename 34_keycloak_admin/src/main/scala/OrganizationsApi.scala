package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.NewOrganization
import dev.coilix.keycloak.admin.model.Organization
import dev.coilix.keycloak.admin.model.OrganizationId
import dev.coilix.keycloak.admin.model.UserId

/**
 * The organizations of a realm (`/admin/realms/{realm}/organizations`), which needs `organizationsEnabled`: their members and
 * invitations, linked identity providers and own groups.
 *
 * ```scala
 * for {
 *   acme <- realm.organizations.create(NewOrganization("Acme", List(OrganizationDomain("acme.example"))))
 *   _    <- realm.organizations.members(acme).add(ann)
 *   _    <- realm.organizations.members(acme).invite(NewInvitation("bob@acme.example"))
 * } yield acme
 * ```
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class OrganizationsApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val organizations: AdminPath = realm / "organizations"

  /** The organizations that match `query`, one page; without attributes when `brief`. */
  def list(
    query: OrganizationQuery = OrganizationQuery(),
    page:  Page              = Page(),
    brief: Boolean           = true
  ): EitherIO[KeycloakError, List[Organization]] =
    client.send(
      AdminRequest.read[List[Organization]](AdminMethod.Get, organizations).withQuery(query.parameters*).paged(page).brief(brief)
    )

  /** The number of organizations that match `query`. */
  def count(query: OrganizationQuery = OrganizationQuery()): EitherIO[KeycloakError, Long] =
    client.send(AdminRequest.read[Long](AdminMethod.Get, organizations / "count").withQuery(query.parameters*))

  /** Creates `organization` and returns its id; `Conflict` when its name or a domain is taken. */
  def create(organization: NewOrganization): EitherIO[KeycloakError, OrganizationId] =
    client.send(AdminRequest.create(organizations, OrganizationId(_)).withJson(organization))

  /** The organization `id` with its attributes. */
  def get(id: OrganizationId): EitherIO[KeycloakError, Organization] =
    client.send(AdminRequest.read[Organization](AdminMethod.Get, organization(id)))

  /** Replaces the organization `id` with `changed`, usually one read and copied. */
  def update(id: OrganizationId, changed: Organization): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, organization(id)).withJson(changed.copy(id = id)))

  /** Deletes the organization `id` with its managed members. */
  def delete(id: OrganizationId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, organization(id)))

  /** The organizations the user `user` is a member of; without attributes when `brief`. */
  def ofMember(user: UserId, brief: Boolean = true): EitherIO[KeycloakError, List[Organization]] =
    client.send(
      AdminRequest.read[List[Organization]](
        AdminMethod.Get,
        organizations / "members" / ("member-id" -> user.value) / "organizations"
      )
        .brief(brief)
    )

  /** The members of the organization `id`. */
  def members(id: OrganizationId): OrganizationMembersApi = OrganizationMembersApi(client, organization(id))

  /** The pending and expired invitations of the organization `id`. */
  def invitations(id: OrganizationId): InvitationsApi = InvitationsApi(client, organization(id))

  /** The identity providers linked to the organization `id`. */
  def identityProviders(id: OrganizationId): OrganizationIdentityProvidersApi =
    OrganizationIdentityProvidersApi(client, organization(id))

  /** The groups of the organization `id`, which the groups of the realm do not show. */
  def groups(id: OrganizationId): OrganizationGroupsApi = OrganizationGroupsApi(client, organization(id))

  private def organization(id: OrganizationId): AdminPath = organizations / ("org-id" -> id.value)
}
