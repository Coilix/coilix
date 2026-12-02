package dev.coilix.demo
package workshop

import dev.coilix.annotation.Service
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.KeycloakAdminClients
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.MemberQuery
import dev.coilix.keycloak.admin.OrganizationsApi
import dev.coilix.keycloak.admin.model.MembershipType
import dev.coilix.keycloak.admin.model.NewInvitation
import dev.coilix.keycloak.admin.model.NewOrganization
import dev.coilix.keycloak.admin.model.OrganizationDomain
import dev.coilix.keycloak.admin.model.OrganizationId

/**
 * The companies whose vehicle fleets the workshop services, each a Keycloak organization of the realm `northside`: opening one
 * invites its fleet manager by e-mail, and the managers count among its members.
 *
 * @param clients
 *   the Admin API clients of the application
 */
@Service
case class FleetCustomers(clients: KeycloakAdminClients) {

  private def organizations: OrganizationsApi = clients.client("northside").realm("northside").organizations

  /** Opens the organization of `company` with its e-mail `domain` and invites `manager`; `Conflict` when the domain is taken. */
  def open(company: String, domain: String, manager: String): EitherIO[KeycloakError, OrganizationId] =
    for {
      id <- organizations.create(NewOrganization(company, List(OrganizationDomain(domain))))
      _  <- organizations.members(id).invite(NewInvitation(manager), clientId = Some(StaffAccounts.Board))
    } yield id

  /** The user names of the members the company `id` manages, such as the fleet managers who accepted the invitation. */
  def managers(id: OrganizationId): EitherIO[KeycloakError, List[String]] =
    organizations.members(id).list(MemberQuery(membershipType = Some(MembershipType.Managed))).map(_.map(_.username).sorted)
}
