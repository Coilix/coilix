package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * The hash of one-time codes (`otpPolicyAlgorithm`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum OtpAlgorithm derives JsonObject {
  @EnumName("HmacSHA1") case HmacSha1
  @EnumName("HmacSHA256") case HmacSha256
  @EnumName("HmacSHA512") case HmacSha512

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
