package dev.coilix.keycloak

import cats.effect.IO
import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import java.time.Instant
import java.util.Date
import java.util.NoSuchElementException
import java.util.UUID
import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration
import scala.jdk.CollectionConverters.*

/**
 * A realm that signs access tokens shaped like those of Keycloak, for tests of applications without a running Keycloak. Its
 * public keys go to the application through [[dev.coilix.keycloak.KeycloakTestRealm.keys]] or a `jwks-uri` with [[jwks]]:
 *
 * ```scala
 * KeycloakTestRealm.generate("shop", "https://login.example.com/realms/shop").flatMap { shop =>
 *   shop.token("user-1", "ann", realmRoles = Set("clerk")).flatMap(token => client.get("/orders", "Authorization" -> s"Bearer $token"))
 * }
 * ```
 *
 * @param name
 *   the name of the realm in `coilix.keycloak.realms`
 * @param issuer
 *   the `iss` claim of its tokens
 * @param signingKey
 *   the private RSA key that signs its tokens, with a key id
 */
case class KeycloakTestRealm(name: String, issuer: String, signingKey: RSAKey) {

  /** The public key set of the realm as JSON, as Keycloak serves it. */
  def jwks: String = JWKSet(signingKey.toPublicJWK).toString

  /** The settings of the realm with the given audience and introspection. */
  def settings(
    audience:      Option[String]                        = None,
    introspection: Option[KeycloakIntrospectionSettings] = None
  ): KeycloakRealmSettings = KeycloakRealmSettings(issuer, None, audience, introspection)

  /** A lightweight access token as Keycloak issues it: signed, with issuer and expiry, but without subject, roles or audience. */
  def lightweightToken(expiresIn: FiniteDuration = 5.minutes): IO[String] =
    IO.realTimeInstant.map(now =>
      signed(
        JWTClaimsSet
          .Builder()
          .issuer(issuer)
          .jwtID(UUID.randomUUID.toString)
          .issueTime(Date.from(now))
          .expirationTime(Date.from(now.plusMillis(expiresIn.toMillis)))
          .claim("typ", "Bearer")
          .build
      )
    )

  /**
   * A token of `subject` named `username` with the realm roles, the roles of each client, the scopes and the extra text claims,
   * valid from now for `expiresIn`.
   */
  def token(
    subject:     String,
    username:    String,
    realmRoles:  Set[String]              = Set.empty,
    clientRoles: Map[String, Set[String]] = Map.empty,
    scopes:      Set[String]              = Set.empty,
    expiresIn:   FiniteDuration           = 5.minutes,
    claims:      Map[String, String]      = Map.empty
  ): IO[String] =
    IO.realTimeInstant.map(now => signed(issued(subject, username, realmRoles, clientRoles, scopes, claims, now, expiresIn)))

  /** `claims` signed with the key of the realm in the compact form. */
  def signed(claims: JWTClaimsSet): String = {
    val header = JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.getKeyID).`type`(JOSEObjectType.JWT).build
    val jwt    = SignedJWT(header, claims)
    jwt.sign(RSASSASigner(signingKey))
    jwt.serialize
  }

  private def issued(
    subject:     String,
    username:    String,
    realmRoles:  Set[String],
    clientRoles: Map[String, Set[String]],
    scopes:      Set[String],
    claims:      Map[String, String],
    now:         Instant,
    expiresIn:   FiniteDuration
  ): JWTClaimsSet =
    claims
      .foldLeft(JWTClaimsSet.Builder())((builder, claim) => builder.claim(claim._1, claim._2))
      .issuer(issuer)
      .subject(subject)
      .jwtID(UUID.randomUUID.toString)
      .issueTime(Date.from(now))
      .expirationTime(Date.from(now.plusMillis(expiresIn.toMillis)))
      .claim("typ", "Bearer")
      .claim("preferred_username", username)
      .claim("realm_access", Map("roles" -> realmRoles.toList.asJava).asJava)
      .claim(
        "resource_access",
        clientRoles.map { case (client, roles) => client -> Map("roles" -> roles.toList.asJava).asJava }.asJava
      )
      .claim("scope", scopes.mkString(" "))
      .build
}

/** Creates [[dev.coilix.keycloak.KeycloakTestRealm]] and serves their keys. */
object KeycloakTestRealm {

  /** A realm with a new 2048-bit RSA key. */
  def generate(name: String, issuer: String): IO[KeycloakTestRealm] =
    IO.blocking(RSAKeyGenerator(2048).keyID(UUID.randomUUID.toString).generate()).map(KeycloakTestRealm(name, issuer, _))

  /** A realm signing with the private RSA key in the JSON Web Key `jwk`, such as a fixed key in test resources. */
  def fromJwk(name: String, issuer: String, jwk: String): KeycloakTestRealm = KeycloakTestRealm(name, issuer, RSAKey.parse(jwk))

  /** A [[dev.coilix.keycloak.JwksSource]] with the public keys of `realms`, chosen by realm name. */
  def keys(realms: KeycloakTestRealm*): JwksSource =
    realm =>
      IO.fromOption(realms.find(_.name == realm.name))(NoSuchElementException(s"No test realm ${realm.name}"))
        .map(found => JWKSet(found.signingKey.toPublicJWK))
}
