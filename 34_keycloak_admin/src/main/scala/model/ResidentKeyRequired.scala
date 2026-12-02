package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * Whether WebAuthn requires a discoverable credential, in the older form of the policy
 * (`requireResidentKey`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum ResidentKeyRequired derives JsonObject {
  @EnumName("not specified") case NotSpecified
  @EnumName("Yes") case Yes
  @EnumName("No") case No

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
