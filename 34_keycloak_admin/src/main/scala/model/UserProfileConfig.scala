package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * The user profile of a realm: the attributes users have, their groups and what happens to other attributes (`UPConfig`).
 * Changing it sends the whole configuration, usually one read and copied.
 *
 * @param unmanagedAttributePolicy
 *   `ENABLED`, `ADMIN_VIEW` or `ADMIN_EDIT` to allow attributes outside the profile; without it they are dropped
 */
case class UserProfileConfig(
  attributes:               List[ProfileAttribute] = Nil,
  groups:                   List[ProfileGroup]     = Nil,
  unmanagedAttributePolicy: Option[String]         = None
) derives JsonObject
