package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A link of a user to an account at an identity provider (`FederatedIdentityRepresentation`).
 *
 * @param identityProvider
 *   the alias of the identity provider
 * @param userId
 *   the id of the account at the provider
 * @param userName
 *   the name of the account at the provider
 */
case class FederatedIdentity(identityProvider: String, userId: String, userName: String) derives JsonObject
