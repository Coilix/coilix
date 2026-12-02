package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An internet domain of an organization, such as `acme.example` (`OrganizationDomainRepresentation`).
 *
 * @param verified
 *   whether the organization proved it owns the domain
 * @param identityProviderAlias
 *   the identity provider that users with an e-mail of the domain sign in with
 * @param autoRedirect
 *   whether those users go to that provider without choosing it
 */
case class OrganizationDomain(
  name:                  String,
  verified:              Boolean        = false,
  identityProviderAlias: Option[String] = None,
  autoRedirect:          Boolean        = false
) derives JsonObject
