package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * Whether the connection to an LDAP server checks certificates with the trust store of Keycloak
 * (`useTruststoreSpi`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum TruststoreUse derives JsonObject {
  @EnumName("always") case Always
  @EnumName("never") case Never
  @EnumName("ldapsOnly") case LdapsOnly

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
