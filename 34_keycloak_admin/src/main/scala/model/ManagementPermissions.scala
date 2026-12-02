package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * Whether fine-grained admin permissions manage a resource (`ManagementPermissionReference`).
 *
 * @param resource
 *   the id of the authorization resource of the permissions
 * @param scopePermissions
 *   the id of the permission of each scope, such as `manage`
 */
case class ManagementPermissions(
  enabled:          Boolean,
  resource:         Option[String]      = None,
  scopePermissions: Map[String, String] = Map.empty
) derives JsonObject
