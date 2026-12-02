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

  test("reads the id, name, roles, scopes, locale and attributes of a Keycloak access token") {
    KeycloakTestRealm.generate("shop", issuer).flatMap { shop =>
      shop.token(
        "user-1",
        "ann",
        realmRoles  = Set("clerk"),
        clientRoles = Map("orders" -> Set("refund"), "empty" -> Set.empty),
        scopes      = Set("openid", "email"),
        claims      = Map("locale" -> "pl", "email" -> "ann@example.com", "azp" -> "shop-ui")
      )
    }.map(token => KeycloakClaimsMapper().principal(verified(SignedJWT.parse(token).getJWTClaimsSet))).assertEquals(
      Right(
        Principal(
          id          = "user-1",
          name        = "ann",
          realmRoles  = Set("clerk"),
          clientRoles = Map("orders" -> Set("refund")),
          scopes      = Set("openid", "email"),
          locale      = Some("pl"),
          attributes  = Map("realm" -> "shop", "email" -> "ann@example.com", "azp" -> "shop-ui")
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

  test("ignores role claims of an unexpected shape") {
    val claims = JWTClaimsSet.Builder().subject("user-1").claim("realm_access", "clerk").claim("resource_access", "orders").build
    assertEquals(
      KeycloakClaimsMapper().principal(verified(claims)).map(p => (p.realmRoles, p.clientRoles)),
      Right((Set.empty, Map.empty))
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
