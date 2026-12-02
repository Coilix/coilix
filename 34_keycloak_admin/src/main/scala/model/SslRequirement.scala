package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * Which requests to a realm must use HTTPS (`sslRequired`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum SslRequirement derives JsonObject {
  @EnumName("all") case All
  @EnumName("external") case External
  @EnumName("none") case None

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
