package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * What a test of an LDAP server checks: the connection, or signing in with the bind user.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum LdapTestAction derives JsonObject {
  @EnumName("testConnection") case Connection
  @EnumName("testAuthentication") case Authentication

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
