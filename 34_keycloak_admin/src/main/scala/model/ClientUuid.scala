package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.ValueType

/** The internal id of a client, used in the paths of the Admin API, not its `clientId`. */
@ValueType
case class ClientUuid(value: String) {
  require(value.nonEmpty, "ClientUuid cannot be empty")
}
