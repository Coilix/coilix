package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An organization of a realm, such as a company whose employees sign in (`OrganizationRepresentation`). Replacing an organization sends one
 * read and copied.
 *
 * @param alias
 *   the short name in tokens and links, set once
 * @param redirectUrl
 *   where users go after accepting an invitation or signing up
 * @param attributes
 *   the attributes, each a list of values
 */
case class Organization(
  id:          OrganizationId,
  name:        String,
  alias:       Option[String]            = None,
  enabled:     Boolean                   = true,
  description: Option[String]            = None,
  redirectUrl: Option[String]            = None,
  attributes:  Map[String, List[String]] = Map.empty,
  domains:     List[OrganizationDomain]  = Nil
) derives JsonObject
