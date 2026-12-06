package dev.coilix.keycloak

import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Principal
import java.time.Instant
import munit.CatsEffectSuite

final class KeycloakClaimsMapperTest extends CatsEffectSuite {

  private val issuer = "https://login.example.com/realms/shop"

  private val realm = KeycloakRealm("shop", KeycloakRealmSettings(issuer))

  private def verified(claims: JWTClaimsSet): VerifiedToken = VerifiedToken(realm, claims, Instant.EPOCH)

  test("reads the id, name, realm roles and roles of the client of the application, locale and attributes of a token") {
    KeycloakTestRealm.generate("shop", issuer).flatMap { shop =>
      shop.token(
        "user-1",
        "ann",
        realmRoles  = Set("clerk"),
        clientRoles = Map("orders" -> Set("refund"), "billing" -> Set("invoice"), "empty" -> Set.empty),
        scopes      = Set("openid", "email"),
        claims      = Map("locale" -> "pl", "email" -> "ann@example.com", "azp" -> "shop-ui")
      )
    }.map(token => KeycloakClaimsMapper(Some("orders")).principal(verified(SignedJWT.parse(token).getJWTClaimsSet))).assertEquals(
      Right(
        Principal(
          id         = "user-1",
          name       = "ann",
          roles      = Set("clerk", "refund"),
          locale     = Some("pl"),
          attributes = Map("realm" -> "shop", "scope" -> "openid email", "email" -> "ann@example.com", "azp" -> "shop-ui")
        )
      )
    )
  }

  test("names a principal without preferred_username by its subject and reads email_verified") {
    val claims = JWTClaimsSet.Builder().subject("service-1").claim("email_verified", true).build
    assertEquals(
      KeycloakClaimsMapper().principal(verified(claims)),
      Right(Principal("service-1", "service-1", attributes = Map("realm" -> "shop", "email_verified" -> "true")))
    )
  }

  test("counts only realm roles without the client of the application") {
    val claims = JWTClaimsSet.Builder()
      .subject("user-1")
      .claim("realm_access", java.util.Map.of("roles", java.util.List.of("clerk")))
      .claim("resource_access", java.util.Map.of("orders", java.util.Map.of("roles", java.util.List.of("refund"))))
      .build
    assertEquals(KeycloakClaimsMapper().principal(verified(claims)).map(_.roles), Right(Set("clerk")))
  }

  test("ignores role claims of an unexpected shape") {
    val claims = JWTClaimsSet.Builder().subject("user-1").claim("realm_access", "clerk").claim("resource_access", "orders").build
    assertEquals(
      KeycloakClaimsMapper(Some("orders")).principal(verified(claims)).map(_.roles),
      Right(Set.empty[String])
    )
  }

  test("refuses a token without subject") {
    assertEquals(
      KeycloakClaimsMapper().principal(verified(JWTClaimsSet.Builder().build)),
      Left(AuthenticationError.InvalidCredentials(
        "the token has no subject; set introspection for its realm to accept lightweight access tokens"
      ))
    )
  }
}
