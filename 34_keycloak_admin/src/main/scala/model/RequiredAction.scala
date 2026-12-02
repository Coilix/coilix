package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A registered required action, such as `UPDATE_PASSWORD` (`RequiredActionProviderRepresentation`).
 *
 * @param defaultAction
 *   whether every new user gets the action
 * @param priority
 *   the order of the action among the actions of a user
 */
case class RequiredAction(
  alias:         RequiredActionAlias,
  name:          String,
  providerId:    Option[String]      = None,
  enabled:       Boolean             = true,
  defaultAction: Boolean             = false,
  priority:      Option[Int]         = None,
  config:        Map[String, String] = Map.empty
) derives JsonObject
