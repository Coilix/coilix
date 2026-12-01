package dev.coilix.keycloak

import cats.effect.IO
import cats.effect.testkit.TestControl
import cats.syntax.all.*
import dev.coilix.cache.Caches
import dev.coilix.cache.CachesSettings
import dev.coilix.security.AuthenticationError
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class CachedRealmKeysTest extends CatsEffectSuite {

  private val issuer = "https://login.example.com/realms/shop"

  private def withKeys[A](source: JwksSource)(use: CachedRealmKeys => IO[A]): IO[A] =
    Caches.default(CachesSettings()).resource[String, RealmKeySet]("keycloak-keys").use { cache =>
      use(CachedRealmKeys(cache, source, 10.seconds))
    }

  test("reads the keys of a realm once for concurrent requests") {
    KeycloakTestRealm.generate("shop", issuer).flatMap { shop =>
      CountingJwksSource.of(KeycloakTestRealm.keys(shop)).flatMap { source =>
        withKeys(source) { keys =>
          List.fill(10)(keys.key(realm(shop), shop.signingKey.getKeyID).value).parSequence.map(_.forall(_.isRight))
        }.product(source.loads.get)
      }
    }.assertEquals((true, 1))
  }

  test("reads the keys again for an unknown key id after the refresh interval, so a rotated key is found") {
    TestControl.executeEmbed(
      (KeycloakTestRealm.generate("shop", issuer), KeycloakTestRealm.generate("shop", issuer)).flatMapN { (before, after) =>
        CountingJwksSource.of(KeycloakTestRealm.keys(before)).flatMap { source =>
          withKeys(source) { keys =>
            for {
              _       <- keys.key(realm(before), before.signingKey.getKeyID).value
              _       <- source.replace(KeycloakTestRealm.keys(after))
              tooSoon <- keys.key(realm(after), after.signingKey.getKeyID).value
              _       <- IO.sleep(11.seconds)
              rotated <- keys.key(realm(after), after.signingKey.getKeyID).value
              loads   <- source.loads.get
            } yield (tooSoon.isLeft, rotated.map(_.getKeyID), loads)
          }.map(_ -> after.signingKey.getKeyID)
        }
      }
    ).map { case ((tooSoon, rotated, loads), keyId) => assertEquals((tooSoon, rotated, loads), (true, Right(keyId), 2)) }
  }

  test("refuses a key id the realm does not have") {
    KeycloakTestRealm.generate("shop", issuer).flatMap { shop =>
      withKeys(KeycloakTestRealm.keys(shop))(_.key(realm(shop), "made-up").value)
    }.assertEquals(Left(AuthenticationError.InvalidCredentials("realm shop has no key made-up")))
  }

  test("reports the keys as unavailable when they cannot be read, and reads them again on the next request") {
    KeycloakTestRealm.generate("shop", issuer).flatMap { shop =>
      CountingJwksSource.of(_ => IO.raiseError(RuntimeException("connection refused"))).flatMap { source =>
        withKeys(source) { keys =>
          for {
            failed <- keys.key(realm(shop), shop.signingKey.getKeyID).value
            _      <- source.replace(KeycloakTestRealm.keys(shop))
            found  <- keys.key(realm(shop), shop.signingKey.getKeyID).value
          } yield (failed, found.isRight)
        }
      }
    }.assertEquals((Left(AuthenticationError.Unavailable("the keys of realm shop could not be read")), true))
  }

  private def realm(test: KeycloakTestRealm): KeycloakRealm = KeycloakRealm(test.name, test.settings())
}
