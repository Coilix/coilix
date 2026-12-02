package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.ValueType

/** The id of a group. */
@ValueType
case class GroupId(value: String) {
  require(value.nonEmpty, "GroupId cannot be empty")
}
