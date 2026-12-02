package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.ValueType

/** The id of a realm or client role. */
@ValueType
case class RoleId(value: String) {
  require(value.nonEmpty, "RoleId cannot be empty")
}
