package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * The family of a key of a realm (`KeyType`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum KeyType derives JsonObject {
  @EnumName("EC") case Ec
  @EnumName("RSA") case Rsa
  @EnumName("OCT") case Oct
  @EnumName("OKP") case Okp
  @EnumName("AKP") case Akp

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
