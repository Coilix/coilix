package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * How an authentication flow runs its steps (`providerId` of a flow): one after another, as one form, or
 * for clients.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum FlowType derives JsonObject {
  @EnumName("basic-flow") case Basic
  @EnumName("form-flow") case Form
  @EnumName("client-flow") case Client

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
