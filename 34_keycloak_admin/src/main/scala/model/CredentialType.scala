package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * The kind of a credential of a user.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum CredentialType derives JsonObject {
  @EnumName("password") case Password
  @EnumName("otp") case Otp
  @EnumName("webauthn") case WebAuthn
  @EnumName("webauthn-passwordless") case WebAuthnPasswordless
  @EnumName("recovery-authn-codes") case RecoveryAuthnCodes

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
