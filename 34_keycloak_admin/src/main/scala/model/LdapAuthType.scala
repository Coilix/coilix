package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * How Keycloak signs in to an LDAP server: anonymously or with a bind user and password.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum LdapAuthType derives JsonObject {
  @EnumName("none") case None
  @EnumName("simple") case Simple

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
