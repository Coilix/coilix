package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.ValueType

/** The id of an organization of a realm. */
@ValueType
case class OrganizationId(value: String) {
  require(value.nonEmpty, "OrganizationId cannot be empty")
}
