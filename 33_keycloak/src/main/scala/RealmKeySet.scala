package dev.coilix.keycloak

import com.nimbusds.jose.jwk.JWK
import com.nimbusds.jose.jwk.JWKSet
import scala.concurrent.duration.FiniteDuration

/**
 * The keys of a realm as kept in the cache `keycloak-keys`.
 *
 * @param keys
 *   the key set read from the realm
 * @param loadedAt
 *   the monotonic time of cats-effect when it was read
 */
case class RealmKeySet(keys: JWKSet, loadedAt: FiniteDuration) {

  /** The key with the id `keyId`, if the set has it. */
  def find(keyId: String): Option[JWK] = Option(keys.getKeyByKeyId(keyId))
}
