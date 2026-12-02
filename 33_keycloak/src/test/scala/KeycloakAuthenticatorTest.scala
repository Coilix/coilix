package dev.coilix.keycloak

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Ref
import cats.effect.testkit.TestControl
import cats.syntax.all.*
import dev.coilix.cache.Caches
import dev.coilix.cache.CachesSettings
import dev.coilix.common.EitherIO
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Credentials
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class KeycloakAuthenticatorTest extends CatsEffectSuite {

  private val issuer = "https://login.example.com/realms/shop"

  private final case class CountingVerifier(delegate: TokenVerifier, calls: Ref[IO, Int]) extends TokenVerifier {
    override def verify(token: String): EitherIO[AuthenticationError, VerifiedToken] =
      EitherT.liftF(calls.update(_ + 1)).flatMap(_ => delegate.verify(token))
  }

  private def authenticating[A](shop: KeycloakTestRealm)(use: (KeycloakAuthenticator, Ref[IO, Int]) => IO[A]): IO[A] = {
    val caches = Caches.default(CachesSettings())
    (caches.resource[String, RealmKeySet]("keycloak-keys"), caches.resource("keycloak-tokens", KeycloakAuthenticator.tokenOptions))
      .tupled
      .use { (keyCache, tokens) =>
        val realms   = List(KeycloakRealm(shop.name, shop.settings()))
        val verifier = KeycloakTokenVerifier(
          realms,
          CachedRealmKeys(keyCache, KeycloakTestRealm.keys(shop), 10.seconds),
          Set(JwsAlgorithm.Rs256),
          30.seconds,
          TokenIntrospector.unavailable
        )
        Ref.of[IO, Int](0).flatMap(calls =>
          use(KeycloakAuthenticator(CountingVerifier(verifier, calls), KeycloakClaimsMapper(), tokens), calls)
        )
      }
  }

  test("verifies a token once and gives its principal from the cache until the token expires") {
    TestControl.executeEmbed(
      KeycloakTestRealm.generate("shop", issuer).flatMap { shop =>
        authenticating(shop) { (authenticator, calls) =>
          for {
            token   <- shop.token("user-1", "ann", realmRoles = Set("clerk"), expiresIn = 1.minute)
            first   <- authenticator.authenticate(Credentials.Bearer(token)).value
            second  <- authenticator.authenticate(Credentials.Bearer(token)).value
            cached  <- calls.get
            _       <- IO.sleep(2.minutes)
            expired <- authenticator.authenticate(Credentials.Bearer(token)).value
            after   <- calls.get
          } yield (first.map(_.realmRoles), second.map(_.name), cached, expired.isLeft, after)
        }
      }
    ).assertEquals((Right(Set("clerk")), Right("ann"), 1, true, 2))
  }

  test("does not keep refused tokens") {
    KeycloakTestRealm.generate("shop", issuer).flatMap { shop =>
      authenticating(shop) { (authenticator, calls) =>
        authenticator.authenticate(Credentials.Bearer("broken")).value *>
          authenticator.authenticate(Credentials.Bearer("broken")).value.product(calls.get)
      }
    }.assertEquals((Left(AuthenticationError.InvalidCredentials("the token is not a signed JWT")), 2))
  }

  test("keys the cache by the digest of the token") {
    assertEquals(KeycloakAuthenticator.digest("abc"), "ungWv48Bz-pBQUDeXa4iI7ADYaOWF3qctBD_YfIAFa0")
  }
}
