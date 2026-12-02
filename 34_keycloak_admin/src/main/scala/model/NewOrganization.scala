package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An organization to create. Keycloak takes `alias` from `name` when it is not given.
 *
 * @param domains
 *   the internet domains, at least one, that no other organization has
 */
case class NewOrganization(
  name:        String,
  domains:     List[OrganizationDomain],
  alias:       Option[String]            = None,
  enabled:     Boolean                   = true,
  description: Option[String]            = None,
  redirectUrl: Option[String]            = None,
  attributes:  Map[String, List[String]] = Map.empty
) derives JsonObject
