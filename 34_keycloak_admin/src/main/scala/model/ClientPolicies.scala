package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * The client policies of a realm (`ClientPoliciesRepresentation`). Replacing them sends `policies` only.
 *
 * @param globalPolicies
 *   the built-in policies of the server, when asked for
 */
case class ClientPolicies(policies: List[ClientPolicy] = Nil, globalPolicies: List[ClientPolicy] = Nil) derives JsonObject
