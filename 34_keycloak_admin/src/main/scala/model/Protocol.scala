package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * The protocol a client, client scope or protocol mapper speaks.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum Protocol derives JsonObject {
  @EnumName("openid-connect") case OpenIdConnect
  @EnumName("saml") case Saml
  @EnumName("docker-v2") case DockerV2
  @EnumName("oid4vc") case Oid4vc

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
