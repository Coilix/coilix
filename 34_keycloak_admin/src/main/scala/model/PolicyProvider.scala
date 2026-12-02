package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A kind of policy or permission a resource server can create (`PolicyProviderRepresentation`).
 *
 * @param type
 *   the type of the policies, such as `role` or `scope`
 * @param group
 *   the group the admin console shows it in, such as `Identity Based`
 */
case class PolicyProvider(
  `type`:      PolicyType,
  name:        Option[String] = None,
  group:       Option[String] = None,
  description: Option[String] = None
) derives JsonObject
