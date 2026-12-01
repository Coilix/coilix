package dev.coilix.keycloak

import com.nimbusds.jwt.JWTClaimsSet
import java.time.Instant

/**
 * An access token whose signature, issuer, time and audience were checked.
 *
 * @param realm
 *   the allowed realm that issued it
 * @param claims
 *   its claims
 * @param expiresAt
 *   its `exp` claim
 */
case class VerifiedToken(realm: KeycloakRealm, claims: JWTClaimsSet, expiresAt: Instant)
