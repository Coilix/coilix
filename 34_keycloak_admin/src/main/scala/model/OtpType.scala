package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * How one-time codes change (`otpPolicyType`): `Totp` with time, `Hotp` with a counter.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum OtpType derives JsonObject {
  @EnumName("totp") case Totp
  @EnumName("hotp") case Hotp

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
