package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * How a confidential client proves who it is when it asks for tokens.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum ClientAuthenticatorType derives JsonObject {
  @EnumName("client-secret") case ClientSecret
  @EnumName("client-jwt") case SignedJwt
  @EnumName("client-secret-jwt") case SecretSignedJwt
  @EnumName("client-x509") case X509

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
