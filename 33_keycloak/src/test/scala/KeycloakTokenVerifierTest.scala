package dev.coilix.keycloak

import cats.data.EitherT
import cats.effect.IO
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import dev.coilix.cache.Caches
import dev.coilix.cache.CachesSettings
import dev.coilix.config.valuetype.Secret
import dev.coilix.security.AuthenticationError
import java.time.Instant
import java.util.Date
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class KeycloakTokenVerifierTest extends CatsEffectSuite {

  private val issuer = "https://login.example.com/realms/shop"

  private val shop = ResourceFunFixture(KeycloakTestRealm.generate("shop", issuer).toResource)

  private def verified(
    realm:         KeycloakTestRealm,
    token:         String,
    audience:      Option[String]                        = None,
    algorithms:    Set[JwsAlgorithm]                     = Set(JwsAlgorithm.Rs256),
    introspection: Option[KeycloakIntrospectionSettings] = None,
    introspector:  TokenIntrospector                     = TokenIntrospector.unavailable
  ): IO[(Either[AuthenticationError, VerifiedToken], Int)] =
    CountingJwksSource.of(KeycloakTestRealm.keys(realm)).flatMap { source =>
      Caches.default(CachesSettings()).resource[String, RealmKeySet]("keycloak-keys").use { cache =>
        val realms = List(KeycloakRealm(realm.name, realm.settings(audience, introspection)))
        KeycloakTokenVerifier(
          realms,
          CachedRealmKeys(cache, source, 10.seconds),
          algorithms,
          30.seconds,
          introspector
        ).verify(token).value
      }.product(source.loads.get)
    }

  private def invalid(reason: String): Left[AuthenticationError, VerifiedToken] =
    Left(AuthenticationError.InvalidCredentials(reason))

  shop.test("verifies a token of an allowed realm signed with its key") { shop =>
    shop.token("user-1", "ann").flatMap(verified(shop, _)).map {
      case (result, _) =>
        assertEquals(result.map(token => (token.realm.name, token.claims.getSubject)), Right(("shop", "user-1")))
    }
  }

  private val apiClient = Some(KeycloakIntrospectionSettings("orders-api", Secret("api-secret")))

  private val endpoint = RealmIntrospection(s"$issuer/protocol/openid-connect/token/introspect", "orders-api", Secret("api-secret"))

  private def introspected(claims: JWTClaimsSet): TokenIntrospector = (asked: RealmIntrospection, _: String) =>
    if (asked == endpoint) EitherT.rightT(claims) else EitherT.leftT(AuthenticationError.Unavailable(s"asked $asked"))

  private def full(audience: String, issuedBy: String = issuer): JWTClaimsSet =
    JWTClaimsSet.Builder().issuer(issuedBy).subject("user-1").audience(audience).claim("preferred_username", "ann").build

  private val refusing: TokenIntrospector =
    (_: RealmIntrospection, _: String) => EitherT.leftT(AuthenticationError.InvalidCredentials("the token is not active"))

  shop.test("completes a lightweight token with the claims Keycloak gives at its introspection endpoint") { shop =>
    shop.lightweightToken().flatMap(token =>
      verified(shop, token, Some("orders-api"), introspection = apiClient, introspector = introspected(full("orders-api")))
    ).map { (result, _) =>
      assertEquals(
        result.map(token => (token.claims.getSubject, token.claims.getStringClaim("preferred_username"))),
        Right(("user-1", "ann"))
      )
    }
  }

  shop.test("checks the audience of a lightweight token on the introspected claims") { shop =>
    shop.lightweightToken().flatMap(token =>
      verified(shop, token, Some("orders-api"), introspection = apiClient, introspector = introspected(full("billing")))
    ).map(_._1).assertEquals(invalid("the token is not meant for orders-api"))
  }

  shop.test("refuses introspected claims of another issuer") { shop =>
    shop.lightweightToken().flatMap(token =>
      verified(shop, token, introspection = apiClient, introspector = introspected(full("orders-api", "https://evil.example.com")))
    ).map(_._1).assertEquals(invalid("the introspected token has another issuer"))
  }

  shop.test("passes on that Keycloak calls a lightweight token inactive") { shop =>
    shop.lightweightToken().flatMap(verified(shop, _, introspection = apiClient, introspector = refusing)).map(_._1).assertEquals(
      invalid("the token is not active")
    )
  }

  shop.test("introspects neither a full token nor a lightweight token of a realm without introspection") { shop =>
    for {
      complete <- shop.token("user-1", "ann").flatMap(verified(shop, _, introspection = apiClient, introspector = refusing))
      light    <- shop.lightweightToken().flatMap(verified(shop, _, introspector = refusing))
    } yield {
      assertEquals(complete._1.map(_.claims.getSubject), Right("user-1"))
      assertEquals(light._1.map(token => Option(token.claims.getSubject)), Right(None))
    }
  }

  shop.test("refuses a token of another issuer without reading any keys") { shop =>
    KeycloakTestRealm.generate("other", "https://login.example.com/realms/other").flatMap(_.token("user-1", "ann")).flatMap(
      verified(shop, _)
    ).assertEquals((invalid("the token is not issued by an allowed realm"), 0))
  }

  shop.test("refuses a token signed with another key under the same key id") { shop =>
    IO.blocking(RSAKeyGenerator(2048).keyID(shop.signingKey.getKeyID).generate())
      .flatMap(key => shop.copy(signingKey = key).token("user-1", "ann"))
      .flatMap(verified(shop, _))
      .map(_._1)
      .assertEquals(invalid("the signature of the token is not valid"))
  }

  shop.test("refuses an expired token beyond the clock skew") { shop =>
    shop.token(
      "user-1",
      "ann",
      expiresIn = (-31).seconds
    ).flatMap(verified(shop, _)).map(_._1).assertEquals(invalid("the token expired"))
  }

  shop.test("accepts a token that expired within the clock skew") { shop =>
    shop.token("user-1", "ann", expiresIn = (-10).seconds).flatMap(verified(shop, _)).map(_._1.isRight).assert
  }

  shop.test("refuses a token that is not valid yet") { shop =>
    val later = Instant.now.plusSeconds(120)
    val token = shop.signed(
      JWTClaimsSet.Builder().issuer(issuer).subject("user-1").notBeforeTime(Date.from(later)).expirationTime(Date.from(
        later.plusSeconds(300)
      )).build
    )
    verified(shop, token).map(_._1).assertEquals(invalid("the token is not valid yet"))
  }

  shop.test("refuses a token without expiry") { shop =>
    verified(shop, shop.signed(JWTClaimsSet.Builder().issuer(issuer).subject("user-1").build)).map(_._1).assertEquals(
      invalid("the token has no expiry")
    )
  }

  shop.test("refuses a token signed with an algorithm that is not allowed") { shop =>
    shop.token("user-1", "ann").flatMap(verified(shop, _, algorithms = Set(JwsAlgorithm.Es256))).map(_._1).assertEquals(
      invalid("the algorithm RS256 is not allowed")
    )
  }

  shop.test("refuses a token for another audience when the realm requires one") { shop =>
    shop.token(
      "user-1",
      "ann",
      claims = Map("aud" -> "billing")
    ).flatMap(verified(shop, _, audience = Some("orders"))).map(_._1).assertEquals(
      invalid("the token is not meant for orders")
    )
  }

  shop.test("accepts a token for the audience of the realm") { shop =>
    shop.token(
      "user-1",
      "ann",
      claims = Map("aud" -> "orders")
    ).flatMap(verified(shop, _, audience = Some("orders"))).map(_._1.isRight).assert
  }

  shop.test("refuses text that is not a signed token") { shop =>
    verified(shop, "not-a-token").map(_._1).assertEquals(invalid("the token is not a signed JWT"))
  }
}
