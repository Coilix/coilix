package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A realm or client role (`RoleRepresentation`). It is also what the role mapping calls send, so a role read from Keycloak
 * can be granted as it is.
 *
 * @param containerId
 *   the id of the realm or the internal id of the client that owns the role
 * @param composites
 *   the roles a composite role contains, when asked for
 */
case class Role(
  id:          RoleId,
  name:        String,
  description: Option[String]            = None,
  composite:   Boolean                   = false,
  clientRole:  Boolean                   = false,
  containerId: Option[String]            = None,
  attributes:  Map[String, List[String]] = Map.empty,
  composites:  Option[RoleComposites]    = None
) derives JsonObject
