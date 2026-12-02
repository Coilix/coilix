package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * The roles a composite role contains, by name (`Composites`).
 *
 * @param realm
 *   the realm roles
 * @param client
 *   the client roles by the `clientId` of their client
 */
case class RoleComposites(realm: List[String] = Nil, client: Map[String, List[String]] = Map.empty) derives JsonObject
