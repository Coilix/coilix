package dev.coilix.keycloak

import cats.effect.IO
import dev.coilix.config.valuetype.Secret
import dev.coilix.context.CoilixModules
import dev.coilix.keycloak.shop.ShopRealm
import dev.coilix.security.Authenticator
import dev.coilix.security.BearerToken
import dev.coilix.security.Credentials
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class KeycloakModuleTest extends CatsEffectSuite with CoilixIOSuite {

  private val issuer = "https://login.example.com/realms/shop"

  private def setup(packages: String, properties: (String, String)*): CoilixTestSetup =
    CoilixTestSetup.forPackages(packages).withProperties(properties*).withIORuntime(munitIORuntime)

  test("reads the realms and the checks from coilix.keycloak") {
    setup(
      "dev.coilix.keycloak.none",
      "coilix.keycloak.realms.shop.issuer"                       -> issuer,
      "coilix.keycloak.realms.shop.audience"                     -> "orders",
      "coilix.keycloak.realms.staff.issuer"                      -> "https://login.example.com/realms/staff",
      "coilix.keycloak.realms.staff.jwks-uri"                    -> "classpath:staff.json",
      "coilix.keycloak.realms.staff.introspection.client-id"     -> "orders-api",
      "coilix.keycloak.realms.staff.introspection.client-secret" -> "api-secret",
      "coilix.keycloak.clock-skew"                               -> "5s",
      "coilix.keycloak.client-id"                                -> "orders",
      "coilix.keycloak.algorithms.0"                             -> "RS256",
      "coilix.keycloak.algorithms.1"                             -> "es256"
    ).useIO {
      IO {
        val settings = bean[KeycloakSettings]
        assertEquals(
          settings.allowedRealms,
          List(
            KeycloakRealm("shop", issuer, s"$issuer/protocol/openid-connect/certs", Some("orders")),
            KeycloakRealm(
              "staff",
              "https://login.example.com/realms/staff",
              "classpath:staff.json",
              None,
              Some(RealmIntrospection(
                "https://login.example.com/realms/staff/protocol/openid-connect/token/introspect",
                "orders-api",
                Secret("api-secret")
              ))
            )
          )
        )
        assertEquals(
          (settings.clockSkew, settings.algorithms, settings.keysRefreshInterval, settings.clientId),
          (5.seconds, List(JwsAlgorithm.Rs256, JwsAlgorithm.Es256), 10.seconds, Some("orders"))
        )
        assertEquals(bean[ClaimsMapper], KeycloakClaimsMapper(Some("orders")))
      }
    }
  }

  test("replaces the authenticator of the security module and reads the keys from jwks-uri") {
    KeycloakTestRealm.generate("shop", issuer).flatMap { shop =>
      IO.blocking(Files.writeString(Files.createTempFile("jwks", ".json"), shop.jwks, StandardCharsets.UTF_8)).flatMap { file =>
        setup(
          "dev.coilix.keycloak.none",
          "coilix.keycloak.realms.shop.issuer"   -> issuer,
          "coilix.keycloak.realms.shop.jwks-uri" -> file.toUri.toString
        ).useIO {
          shop.token("user-1", "ann", realmRoles = Set("clerk")).flatMap { token =>
            bean[Authenticator].authenticate(BearerToken(token)).value.map { found =>
              assertEquals(
                (bean[Authenticator].getClass, found.map(_.roles)),
                (classOf[KeycloakAuthenticator], Right(Set("clerk")))
              )
            }
          }
        }
      }
    }
  }

  test("lets the application replace the source of the keys") {
    setup("dev.coilix.keycloak.shop", "coilix.keycloak.realms.shop.issuer" -> ShopRealm.issuer).useIO {
      ShopRealm.realm.token("user-2", "bob").flatMap { token =>
        bean[Authenticator].authenticate(BearerToken(token)).value.map(found =>
          assertEquals(found.map(_.name), Right("bob"))
        )
      }
    }
  }

  test("names the module keycloak") {
    assertEquals(CoilixModules.keyOf(KeycloakModule), Some("keycloak"))
  }
}
