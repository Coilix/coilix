package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A mapper that copies data of an identity provider into the user, such as a claim into an attribute
 * (`IdentityProviderMapperRepresentation`). A new mapper has no id.
 *
 * @param identityProviderMapper
 *   the id of the mapper type, such as `oidc-user-attribute-idp-mapper`
 * @param config
 *   the settings of the mapper type, such as `claim` and `user.attribute`
 */
case class IdentityProviderMapper(
  id:                     Option[String]      = None,
  name:                   String,
  identityProviderAlias:  String,
  identityProviderMapper: String,
  config:                 Map[String, String] = Map.empty
) derives JsonObject
