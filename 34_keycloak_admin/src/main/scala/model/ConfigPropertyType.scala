package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * How the admin console edits a setting of a provider (`ProviderConfigProperty`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum ConfigPropertyType derives JsonObject {
  @EnumName("boolean") case Switch
  @EnumName("Integer") case Integer
  @EnumName("Number") case Number
  @EnumName("String") case Line
  @EnumName("MultivaluedString") case Lines
  @EnumName("Script") case Script
  @EnumName("File") case File
  @EnumName("Role") case Role
  @EnumName("Group") case Group
  @EnumName("List") case Choice
  @EnumName("MultivaluedList") case Choices
  @EnumName("ClientList") case ClientList
  @EnumName("UserProfileAttributeList") case UserProfileAttributeList
  @EnumName("Text") case Text
  @EnumName("Map") case Pairs
  @EnumName("Url") case Url
  @EnumName("IdentityProviderMultiList") case IdentityProviderMultiList
  @EnumName("ClaimDisplay") case ClaimDisplay
  @EnumName("Password") case Password

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
