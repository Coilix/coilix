package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * Whether a key of a realm signs new tokens (`Active`), only checks older ones (`Passive`) or is not used.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum KeyStatus derives JsonObject {
  @EnumName("ACTIVE") case Active
  @EnumName("PASSIVE") case Passive
  @EnumName("DISABLED") case Disabled

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
