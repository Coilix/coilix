package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * How the browser asks the user for a passkey (`mediation` of the Credential Management API).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum CredentialMediation derives JsonObject {
  @EnumName("silent") case Silent
  @EnumName("optional") case Optional
  @EnumName("conditional") case Conditional
  @EnumName("required") case Required

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
