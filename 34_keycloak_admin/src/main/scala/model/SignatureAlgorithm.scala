package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * An algorithm that signs tokens or WebAuthn credentials, by its JOSE name.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum SignatureAlgorithm derives JsonObject {
  @EnumName("HS256") case Hs256
  @EnumName("HS384") case Hs384
  @EnumName("HS512") case Hs512
  @EnumName("RS256") case Rs256
  @EnumName("RS384") case Rs384
  @EnumName("RS512") case Rs512
  @EnumName("PS256") case Ps256
  @EnumName("PS384") case Ps384
  @EnumName("PS512") case Ps512
  @EnumName("ES256") case Es256
  @EnumName("ES384") case Es384
  @EnumName("ES512") case Es512
  @EnumName("EdDSA") case EdDsa
  @EnumName("Ed25519") case Ed25519
  @EnumName("Ed448") case Ed448
  @EnumName("ML-DSA-44") case MlDsa44
  @EnumName("ML-DSA-65") case MlDsa65
  @EnumName("ML-DSA-87") case MlDsa87

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
