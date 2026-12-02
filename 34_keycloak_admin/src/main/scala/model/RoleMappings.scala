package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * The roles granted directly to a user or group (`MappingsRepresentation`).
 *
 * @param realmMappings
 *   the realm roles
 * @param clientMappings
 *   the client roles by the `clientId` of their client
 */
case class RoleMappings(
  realmMappings:  List[Role]                      = Nil,
  clientMappings: Map[String, ClientRoleMappings] = Map.empty
) derives DecoderObject
