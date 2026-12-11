package dev.coilix.keycloak

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.cache.Caches
import dev.coilix.cache.CachesSettings
import java.net.ConnectException
import munit.CatsEffectSuite
import org.http4s.HttpApp
import org.http4s.Method
import org.http4s.Request
import org.http4s.Response
import org.http4s.Status
import org.http4s.Uri
import org.http4s.client.Client
import scala.concurrent.duration.DurationInt

final class KeycloakMetricsTest extends CatsEffectSuite {

  private val issuer = "https://login.example.com/realms/shop"

  private val shop = ResourceFunFixture(KeycloakTestRealm.generate("shop", issuer).toResource)

  private def checked(realm: KeycloakTestRealm, tokens: List[String]): IO[List[String]] =
    RecordingMetrics.make.flatMap { recording =>
      Caches.default(CachesSettings()).resource[String, RealmKeySet]("keycloak-keys").use { cache =>
        val verifier = KeycloakTokenVerifier(
          List(KeycloakRealm(realm.name, realm.settings(None, None))),
          CachedRealmKeys(cache, KeycloakTestRealm.keys(realm), 10.seconds),
          Set(JwsAlgorithm.Rs256),
          30.seconds,
          TokenIntrospector.unavailable,
          recording.keycloak
        )
        tokens.traverse_(verifier.verify(_).value)
      } *> recording.lines.get
    }

  shop.test("counts the checked tokens by realm and result, with an unknown realm for a token of no allowed realm") { shop =>
    val stranger = KeycloakTestRealm.generate("other", "https://login.example.com/realms/other")
    (shop.token("user-1", "ann"), shop.token("user-2", "bob", expiresIn = (-5).minutes), stranger.flatMap(_.token("user-3", "eve")))
      .flatMapN((valid, expired, foreign) => checked(shop, List(valid, expired, foreign, "not-a-token")))
      .map(lines =>
        assertEquals(
          lines,
          List(
            "coilix_keycloak_tokens_total{realm=shop,result=valid}",
            "coilix_keycloak_tokens_total{realm=shop,result=invalid}",
            "coilix_keycloak_tokens_total{realm=unknown,result=invalid}",
            "coilix_keycloak_tokens_total{realm=unknown,result=invalid}"
          )
        )
      )
  }

  test("times the requests of a client with the realm of the path and the status of the answer") {
    val keycloak = Client.fromHttpApp(HttpApp[IO](request =>
      IO.pure(Response[IO](if (request.uri.path.renderString.contains("/shop/")) Status.Ok else Status.NotFound))
    ))
    val refused  = Client[IO](_ => IO.raiseError(ConnectException("refused")).toResource)
    RecordingMetrics.make.flatMap { recording =>
      val jwks = recording.keycloak.measured(keycloak, KeycloakMetrics.Jwks)
      for {
        _     <- jwks.status(get("https://login.example.com/realms/shop/protocol/openid-connect/certs"))
        _     <- jwks.status(get("https://login.example.com/realms/north%20side/protocol/openid-connect/certs"))
        _     <- recording.keycloak.measured(refused, KeycloakMetrics.Introspection).status(get("https://login.example.com/x")).attempt
        lines <- recording.lines.get
      } yield assertEquals(
        lines,
        List(
          "coilix_keycloak_requests_duration_seconds{client=shop,operation=jwks,status=200}",
          "coilix_keycloak_requests_duration_seconds{client=north side,operation=jwks,status=404}",
          "coilix_keycloak_requests_duration_seconds{client=unknown,operation=introspection,status=error}"
        )
      )
    }
  }

  test("times an effect with the status read from its answer, or error when it fails") {
    RecordingMetrics.make.flatMap { recording =>
      val metrics = recording.keycloak
      metrics.timed("main", "GET /admin/realms")(IO.pure(204))(identity) *>
        metrics.timed("main", "GET /admin/realms")(IO.raiseError[Int](ConnectException("refused")))(identity).attempt *>
        recording.lines.get.assertEquals(List(
          "coilix_keycloak_requests_duration_seconds{client=main,operation=GET /admin/realms,status=204}",
          "coilix_keycloak_requests_duration_seconds{client=main,operation=GET /admin/realms,status=error}"
        ))
    }
  }

  private def get(uri: String): Request[IO] = Request[IO](Method.GET, Uri.unsafeFromString(uri))
}
