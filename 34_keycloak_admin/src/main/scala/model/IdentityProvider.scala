package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An identity provider users can sign in with, such as Google or another OpenID Connect server (`IdentityProviderRepresentation`).
 * The same type is read, created and changed; Keycloak masks the client secret in `config` when it is read.
 *
 * @param organizationLinks
 *   the organizations the provider serves, changed through [[dev.coilix.keycloak.admin.OrganizationIdentityProvidersApi]]
 * @param alias
 *   the name of the provider in the realm, used in paths and redirect URIs
 * @param providerId
 *   the type, such as `oidc`, `keycloak-oidc`, `saml`, `google` or `github`
 * @param internalId
 *   the id Keycloak gives the provider
 * @param trustEmail
 *   whether e-mails from the provider count as verified
 * @param storeToken
 *   whether Keycloak keeps the tokens of the provider for the user
 * @param linkOnly
 *   whether the provider only links accounts and cannot be used to sign in
 * @param firstBrokerLoginFlowAlias
 *   the flow run at the first sign-in through the provider
 * @param config
 *   the settings of the provider type, such as `clientId`, `clientSecret` and `authorizationUrl`
 * @param types
 *   what the provider can be used for, set by Keycloak
 */
case class IdentityProvider(
  alias:                     String,
  providerId:                String,
  displayName:               Option[String]         = None,
  internalId:                Option[String]         = None,
  enabled:                   Boolean                = true,
  trustEmail:                Boolean                = false,
  storeToken:                Boolean                = false,
  addReadTokenRoleOnCreate:  Boolean                = false,
  authenticateByDefault:     Boolean                = false,
  linkOnly:                  Boolean                = false,
  hideOnLogin:               Boolean                = false,
  firstBrokerLoginFlowAlias: Option[String]         = None,
  postBrokerLoginFlowAlias:  Option[String]         = None,
  config:                    Map[String, String]    = Map.empty,
  types:                     List[String]           = Nil,
  organizationLinks:         List[OrganizationLink] = Nil
) derives JsonObject
