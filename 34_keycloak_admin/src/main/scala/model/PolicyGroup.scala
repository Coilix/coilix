package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A group of a group policy, by id or, when new, by path such as `/north`.
 *
 * @param extendChildren
 *   whether members of its subgroups count too
 */
case class PolicyGroup(id: Option[String] = None, path: Option[String] = None, extendChildren: Boolean = false)
    derives JsonObject
