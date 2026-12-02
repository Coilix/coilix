package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * What a key of a realm is for (`KeyUse`): signing, encryption or SPIFFE tokens.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum KeyUse derives JsonObject {
  @EnumName("SIG") case Signature
  @EnumName("ENC") case Encryption
  @EnumName("JWT_SVID") case JwtSvid

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
