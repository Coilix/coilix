package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * Whether WebAuthn asks the authenticator for proof of its make (`attestationConveyancePreference`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum AttestationConveyance derives JsonObject {
  @EnumName("not specified") case NotSpecified
  @EnumName("none") case None
  @EnumName("indirect") case Indirect
  @EnumName("direct") case Direct
  @EnumName("enterprise") case Enterprise

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
