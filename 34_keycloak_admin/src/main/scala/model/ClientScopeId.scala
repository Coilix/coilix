package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.ValueType

/** The id of a client scope. */
@ValueType
case class ClientScopeId(value: String) {
  require(value.nonEmpty, "ClientScopeId cannot be empty")
}
