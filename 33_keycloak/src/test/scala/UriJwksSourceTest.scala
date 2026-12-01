package dev.coilix.keycloak

import cats.effect.IO
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import munit.CatsEffectSuite
import org.http4s.HttpApp
import org.http4s.Response
import org.http4s.Status
import org.http4s.client.Client

final class UriJwksSourceTest extends CatsEffectSuite {

  private val keycloak = Client.fromHttpApp[IO](HttpApp[IO] { request =>
    if (request.uri.path.renderString == "/realms/shop/protocol/openid-connect/certs")
      KeycloakTestRealm.generate("shop", "x").map(realm => Response[IO]().withEntity(realm.jwks))
    else IO.pure(Response[IO](Status.NotFound))
  })

  private def realm(jwksUri: String): KeycloakRealm =
    KeycloakRealm("shop", KeycloakRealmSettings("https://login.example.com/realms/shop", Some(jwksUri)))

  test("reads the keys from the certificates endpoint of the issuer over HTTP") {
    val shop = KeycloakRealm("shop", KeycloakRealmSettings("http://keycloak/realms/shop"))
    UriJwksSource(keycloak).load(shop).map(_.getKeys.size).assertEquals(1)
  }

  test("reads the keys from the classpath") {
    UriJwksSource(keycloak).load(realm("classpath:keycloak/northside-jwks.json")).map(_.getKeys.get(0).getKeyID).assertEquals(
      "northside-2026"
    )
  }

  test("reads the keys from a file") {
    KeycloakTestRealm.generate("shop", "x").flatMap { shop =>
      IO.blocking(Files.writeString(Files.createTempFile("jwks", ".json"), shop.jwks, StandardCharsets.UTF_8)).flatMap { file =>
        UriJwksSource(
          keycloak
        ).load(realm(file.toUri.toString)).map(_.getKeys.get(0).getKeyID).assertEquals(shop.signingKey.getKeyID)
      }
    }
  }

  test("fails for a missing classpath resource") {
    UriJwksSource(keycloak).load(realm("classpath:keycloak/missing.json")).attempt.map(_.left.map(_.getMessage)).assertEquals(
      Left("No classpath resource keycloak/missing.json")
    )
  }

  test("publishes only the public part of the key of a test realm") {
    KeycloakTestRealm.generate(
      "shop",
      "x"
    ).map(shop => (shop.jwks.contains("\"n\""), shop.jwks.contains("\"d\""))).assertEquals((true, false))
  }
}
