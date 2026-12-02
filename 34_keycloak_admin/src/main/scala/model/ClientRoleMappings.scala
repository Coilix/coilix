package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * The roles of one client granted to a user or group (`ClientMappingsRepresentation`).
 *
 * @param id
 *   the internal id of the client
 * @param client
 *   the `clientId` of the client
 */
case class ClientRoleMappings(id: ClientUuid, client: String, mappings: List[Role] = Nil) derives DecoderObject
