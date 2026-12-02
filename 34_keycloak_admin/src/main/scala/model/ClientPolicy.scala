package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A client policy of a realm: the clients its conditions select get the checks of its profiles (`ClientPolicyRepresentation`).
 *
 * @param profiles
 *   the names of the client profiles
 */
case class ClientPolicy(
  name:        String,
  description: Option[String]              = None,
  enabled:     Boolean                     = true,
  conditions:  List[ClientPolicyCondition] = Nil,
  profiles:    List[String]                = Nil
) derives JsonObject
