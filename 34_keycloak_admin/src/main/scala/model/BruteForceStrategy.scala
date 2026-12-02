package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * How the wait after failed sign-ins grows (`BruteForceStrategy`): `Linear` adds the same time,
 * `Multiple` doubles it.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum BruteForceStrategy derives JsonObject {
  @EnumName("LINEAR") case Linear
  @EnumName("MULTIPLE") case Multiple

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
