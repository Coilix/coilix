package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A client scope of a client scope policy.
 *
 * @param id
 *   the id of the client scope; a new policy may give its name
 * @param required
 *   whether the request must have this scope, and not only one of the scopes
 */
case class PolicyClientScope(id: String, required: Boolean = false) derives JsonObject
