package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An authorization scope of a resource server, an action on its resources such as `view` (`ScopeRepresentation`). A new scope
 * has no id.
 */
case class AuthorizationScope(
  id:          Option[String] = None,
  name:        String,
  displayName: Option[String] = None,
  iconUri:     Option[String] = None
) derives JsonObject
