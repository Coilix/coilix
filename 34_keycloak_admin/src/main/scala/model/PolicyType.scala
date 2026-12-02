package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * The kind of an authorization policy or permission, by the id of its provider.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum PolicyType derives JsonObject {
  @EnumName("role") case Role
  @EnumName("user") case User
  @EnumName("client") case Client
  @EnumName("group") case Group
  @EnumName("client-scope") case ClientScope
  @EnumName("time") case Time
  @EnumName("regex") case Regex
  @EnumName("aggregate") case Aggregate
  @EnumName("resource") case Resource
  @EnumName("scope") case Scope
  @EnumName("js") case JavaScript

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
