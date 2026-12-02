package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.Group
import dev.coilix.keycloak.admin.model.Member
import dev.coilix.keycloak.admin.model.MembershipType
import dev.coilix.keycloak.admin.model.NewInvitation
import dev.coilix.keycloak.admin.model.Organization
import dev.coilix.keycloak.admin.model.UserId
import io.circe.Json
import java.util.Locale

/**
 * The members of an organization (`.../organizations/{org-id}/members`) and the invitations that make new ones. Invitations
 * need the e-mail settings of the realm.
 *
 * @param client
 *   sends the calls
 * @param organization
 *   the path of the organization
 */
case class OrganizationMembersApi(client: KeycloakAdminClient, organization: AdminPath) {

  private val members: AdminPath = organization / "members"

  /** The members that match `query`, one page. */
  def list(query: MemberQuery = MemberQuery(), page: Page = Page(), brief: Boolean = true): EitherIO[KeycloakError, List[Member]] =
    client.send(AdminRequest.read[List[Member]](AdminMethod.Get, members).withQuery(query.parameters*).paged(page).brief(brief))

  /** The number of members. */
  def count: EitherIO[KeycloakError, Long] = client.send(AdminRequest.read[Long](AdminMethod.Get, members / "count"))

  /** Makes the existing user `user` an unmanaged member; `Conflict` when it is one already. */
  def add(user: UserId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, members).withJson(Json.fromString(user.value)))

  /** The member `user`. */
  def get(user: UserId): EitherIO[KeycloakError, Member] = client.send(AdminRequest.read[Member](AdminMethod.Get, member(user)))

  /** Removes the member `user`; a managed member is deleted from the realm. */
  def remove(user: UserId): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, member(user)))

  /** Makes the member `user` managed by the organization or not. */
  def changeType(user: UserId, membershipType: MembershipType): EitherIO[KeycloakError, Unit] =
    client.send(
      AdminRequest
        .run(AdminMethod.Put, member(user) / "membership-type")
        .withJson(Json.fromString(membershipType.toString.toUpperCase(Locale.ROOT)))
    )

  /** The groups of the organization the member `user` belongs to, one page. */
  def groups(
    user:   UserId,
    search: Option[String] = None,
    page:   Page           = Page(),
    brief:  Boolean        = true
  ): EitherIO[KeycloakError, List[Group]] =
    client.send(AdminRequest.read[List[Group]](AdminMethod.Get, member(user) / "groups").search(search).paged(page).brief(brief))

  /** The organizations the member `user` belongs to. */
  def organizations(user: UserId, brief: Boolean = true): EitherIO[KeycloakError, List[Organization]] =
    client.send(AdminRequest.read[List[Organization]](AdminMethod.Get, member(user) / "organizations").brief(brief))

  /** E-mails the existing user `user` a link that makes it a member. */
  def inviteExisting(user: UserId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, members / "invite-existing-user").withForm("id" -> Some(user.value)))

  /**
   * E-mails `invitation` a link to register and join; with `clientId`, the link leads back to that client. `Conflict` when the
   * person is a member already.
   */
  def invite(invitation: NewInvitation, clientId: Option[String] = None): EitherIO[KeycloakError, Unit] =
    client.send(
      AdminRequest
        .run(AdminMethod.Post, members / "invite-user")
        .withQuery("client_id" -> clientId)
        .withForm("email" -> Some(invitation.email), "firstName" -> invitation.firstName, "lastName" -> invitation.lastName)
    )

  private def member(user: UserId): AdminPath = members / ("member-id" -> user.value)
}
