package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * The client types of a realm (`ClientTypesRepresentation`), a preview feature of Keycloak (`client-types`).
 *
 * @param globalClientTypes
 *   the built-in types of the server
 */
case class ClientTypes(clientTypes: List[ClientType] = Nil, globalClientTypes: List[ClientType] = Nil)

/** Reads and writes [[dev.coilix.keycloak.admin.model.ClientTypes]] with the field names of Keycloak. */
object ClientTypes {

  /** `clientTypes` as `client-types` and `globalClientTypes` as `global-client-types`. */
  given JsonObject[ClientTypes] =
    RenamedFields(JsonObject.derived[ClientTypes], "clientTypes" -> "client-types", "globalClientTypes" -> "global-client-types")
}
