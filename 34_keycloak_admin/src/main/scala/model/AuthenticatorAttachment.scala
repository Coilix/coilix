package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * Which authenticators WebAuthn accepts (`authenticatorAttachment`): built into the device or
 * roaming, such as a security key.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum AuthenticatorAttachment derives JsonObject {
  @EnumName("not specified") case NotSpecified
  @EnumName("platform") case Platform
  @EnumName("cross-platform") case CrossPlatform

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
