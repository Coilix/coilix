package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * The kind of object a partial import added, replaced or skipped.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum ImportedResourceType derives JsonObject {
  @EnumName("USER") case User
  @EnumName("GROUP") case Group
  @EnumName("CLIENT") case Client
  @EnumName("IDP") case IdentityProvider
  @EnumName("IDP_MAPPER") case IdentityProviderMapper
  @EnumName("REALM_ROLE") case RealmRole
  @EnumName("CLIENT_ROLE") case ClientRole

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
