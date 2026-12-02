package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * How an identity provider serves an organization (`OrganizationIdentityProviderLinkRepresentation`).
 *
 * @param autoMembership
 *   whether users who sign in through the provider join the organization
 * @param membershipType
 *   the membership those users get
 */
case class OrganizationLink(
  organizationId: Option[OrganizationId] = None,
  autoMembership: Boolean                = false,
  membershipType: Option[MembershipType] = None
) derives JsonObject
