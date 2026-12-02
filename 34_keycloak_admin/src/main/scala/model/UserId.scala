package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.ValueType

/** The id of a user. Users of a user federation, such as LDAP, have ids that are not UUIDs, so it is text. */
@ValueType
case class UserId(value: String) {
  require(value.nonEmpty, "UserId cannot be empty")
}
