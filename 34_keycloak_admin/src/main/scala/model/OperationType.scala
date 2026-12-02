package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * What an administrator did, as an admin event records it (`OperationType`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum OperationType derives JsonObject {
  @EnumName("CREATE") case Create
  @EnumName("UPDATE") case Update
  @EnumName("DELETE") case Delete
  @EnumName("ACTION") case Action

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
