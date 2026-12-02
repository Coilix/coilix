package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A role of a role policy.
 *
 * @param id
 *   the id of the role; a new policy may give the name of a realm role
 * @param required
 *   whether the user must have this role, and not only one of the roles
 */
case class PolicyRole(id: String, required: Boolean = false) derives JsonObject
