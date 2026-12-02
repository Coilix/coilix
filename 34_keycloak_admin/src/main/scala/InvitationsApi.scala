package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.Invitation

/**
 * The invitations of an organization sent to people without an account (`.../organizations/{org-id}/invitations`).
 * [[dev.coilix.keycloak.admin.OrganizationMembersApi.invite]] sends them.
 *
 * @param client
 *   sends the calls
 * @param organization
 *   the path of the organization
 */
case class InvitationsApi(client: KeycloakAdminClient, organization: AdminPath) {

  private val invitations: AdminPath = organization / "invitations"

  /** The invitations that match `query`, one page. */
  def list(query: InvitationQuery = InvitationQuery(), page: Page = Page()): EitherIO[KeycloakError, List[Invitation]] =
    client.send(AdminRequest.read[List[Invitation]](AdminMethod.Get, invitations).withQuery(query.parameters*).paged(page))

  /** The invitation `id`. */
  def get(id: String): EitherIO[KeycloakError, Invitation] =
    client.send(AdminRequest.read[Invitation](AdminMethod.Get, invitation(id)))

  /** Withdraws the invitation `id`, whose link stops working. */
  def delete(id: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, invitation(id)))

  /** Sends the invitation `id` again with a new expiry. */
  def resend(id: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, invitation(id) / "resend"))

  private def invitation(id: String): AdminPath = invitations / ("id" -> id)
}
