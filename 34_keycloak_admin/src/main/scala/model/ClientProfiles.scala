package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * The client profiles of a realm (`ClientProfilesRepresentation`). Replacing them sends `profiles` only.
 *
 * @param globalProfiles
 *   the built-in profiles of the server, such as `fapi-1-baseline`, when asked for
 */
case class ClientProfiles(profiles: List[ClientProfile] = Nil, globalProfiles: List[ClientProfile] = Nil) derives JsonObject
