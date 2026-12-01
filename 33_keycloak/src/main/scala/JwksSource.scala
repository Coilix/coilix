package dev.coilix.keycloak

import cats.effect.IO
import com.nimbusds.jose.jwk.JWKSet

/**
 * Reads the public keys of a realm. The module reads them from `jwks-uri` with [[dev.coilix.keycloak.UriJwksSource]]; a bean of
 * this type replaces it, for example in a test with the keys of [[dev.coilix.keycloak.KeycloakTestRealm]]:
 *
 * ```scala
 * CoilixTestSetup.forPackages("com.example").replaceBean[JwksSource](KeycloakTestRealm.keys(shop))
 * ```
 */
trait JwksSource {

  /** The current keys of `realm`; fails when they cannot be read. */
  def load(realm: KeycloakRealm): IO[JWKSet]
}
