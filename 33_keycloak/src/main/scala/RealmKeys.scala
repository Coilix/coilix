package dev.coilix.keycloak

import com.nimbusds.jose.jwk.JWK
import dev.coilix.common.EitherIO
import dev.coilix.security.AuthenticationError

/** Finds the public key that signed a token of a realm. */
trait RealmKeys {

  /**
   * The key with the id `keyId` of `realm`: `InvalidCredentials` when the realm has no such key, and `Unavailable` when its keys
   * cannot be read.
   */
  def key(realm: KeycloakRealm, keyId: String): EitherIO[AuthenticationError, JWK]
}
