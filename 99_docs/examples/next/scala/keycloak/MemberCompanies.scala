package com.example
package keycloak

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.KeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.OrganizationsApi
import dev.coilix.keycloak.admin.model.MembershipType
import dev.coilix.keycloak.admin.model.NewGroup
import dev.coilix.keycloak.admin.model.NewInvitation
import dev.coilix.keycloak.admin.model.NewOrganization
import dev.coilix.keycloak.admin.model.OrganizationDomain
import dev.coilix.keycloak.admin.model.OrganizationId
import dev.coilix.keycloak.admin.model.OrganizationLink
import dev.coilix.keycloak.admin.model.UserId

final class MemberCompanies(client: KeycloakAdminClient) {
  private def organizations: OrganizationsApi = client.realm("staff").organizations

  def open(company: String, domain: String, admin: String): EitherIO[KeycloakError, OrganizationId] =
    for {
      id <- organizations.create(NewOrganization(company, List(OrganizationDomain(domain))))
      _  <- organizations.groups(id).create(NewGroup("managers"))
      _  <- organizations.members(id).invite(NewInvitation(admin))
    } yield id

  def connectSignIn(id: OrganizationId, alias: String): EitherIO[KeycloakError, Unit] =
    for {
      _ <- organizations.identityProviders(id).add(alias)
      _ <- organizations.identityProviders(id).update(
             alias,
             OrganizationLink(autoMembership = true, membershipType = Some(MembershipType.Managed))
           )
    } yield ()

  def addManager(id: OrganizationId, user: UserId): EitherIO[KeycloakError, Unit] =
    for {
      _        <- organizations.members(id).add(user)
      managers <- organizations.groups(id).byPath("/managers")
      _        <- organizations.groups(id).addMember(managers.id, user)
    } yield ()
}
