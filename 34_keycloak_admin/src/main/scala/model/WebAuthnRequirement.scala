package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * How strongly WebAuthn asks for a feature of the authenticator, such as checking the user or keeping a
 * discoverable credential.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum WebAuthnRequirement derives JsonObject {
  @EnumName("not specified") case NotSpecified
  @EnumName("required") case Required
  @EnumName("preferred") case Preferred
  @EnumName("discouraged") case Discouraged

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
