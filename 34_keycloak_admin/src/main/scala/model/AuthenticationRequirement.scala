package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * Whether a step of an authentication flow must, may or must not run (`Requirement`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum AuthenticationRequirement derives JsonObject {
  @EnumName("REQUIRED") case Required
  @EnumName("CONDITIONAL") case Conditional
  @EnumName("ALTERNATIVE") case Alternative
  @EnumName("DISABLED") case Disabled

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
