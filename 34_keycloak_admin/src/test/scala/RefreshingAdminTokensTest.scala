package dev.coilix.keycloak.admin

import cats.effect.IO
import cats.effect.Ref
import cats.effect.testkit.TestControl
import cats.syntax.all.*
import dev.coilix.config.valuetype.Secret
import munit.CatsEffectSuite
import org.http4s.Status
import org.http4s.Uri
import scala.concurrent.duration.DurationInt

final class RefreshingAdminTokensTest extends CatsEffectSuite {

  private val settings =
    AdminClientSettings(FakeKeycloak.base, realm = "staff", clientId = "provisioner", clientSecret = Some(Secret("s3cret")))

  private def tokensOf(keycloak: FakeKeycloak, chosen: AdminClientSettings = settings): IO[RefreshingAdminTokens] =
    IO.fromEither(chosen.grant.leftMap(IllegalArgumentException(_)))
      .flatMap(RefreshingAdminTokens.of("main", Uri.unsafeFromString(chosen.url), chosen, _, keycloak.http))

  test("signs in once for concurrent calls with the client credentials of the client") {
    FakeKeycloak.of(PartialFunction.empty).flatMap { keycloak =>
      tokensOf(keycloak).flatMap(tokens => List.fill(10)(tokens.current.value).parSequence).product(keycloak.requests)
    }.map { (tokens, calls) =>
      assertEquals(tokens.distinct, List(Right("token-1")))
      assertEquals(
        calls.map(call => call.path -> call.body),
        List(
          "/realms/staff/protocol/openid-connect/token" ->
            "grant_type=client_credentials&client_id=provisioner&client_secret=s3cret"
        )
      )
    }
  }

  test("replaces the token before it expires, with its refresh token") {
    TestControl.executeEmbed(
      FakeKeycloak.withTokens {
        case call if call.body.contains("grant_type=client_credentials") =>
          FakeKeycloak.json(Status.Ok, FakeKeycloak.token(1, refresh = true))
        case call if call.body.contains("grant_type=refresh_token")      => FakeKeycloak.json(Status.Ok, FakeKeycloak.token(2))
      }.flatMap { keycloak =>
        tokensOf(keycloak).flatMap { tokens =>
          for {
            first  <- tokens.current.value
            same   <- tokens.current.value
            _      <- IO.sleep(291.seconds)
            second <- tokens.current.value
            calls  <- keycloak.requests
          } yield (first, same, second, calls.map(_.body.takeWhile(_ != '&')))
        }
      }
    ).assertEquals((
      Right("token-1"),
      Right("token-1"),
      Right("token-2"),
      List("grant_type=client_credentials", "grant_type=refresh_token")
    ))
  }

  test("signs in again when Keycloak refuses the refresh token") {
    TestControl.executeEmbed(
      Ref.of[IO, Int](0).flatMap { signIns =>
        FakeKeycloak.withTokens {
          case call if call.body.contains("grant_type=client_credentials") =>
            signIns.updateAndGet(_ + 1).flatMap(number => FakeKeycloak.json(Status.Ok, FakeKeycloak.token(number, refresh = true)))
          case call if call.body.contains("grant_type=refresh_token")      =>
            FakeKeycloak.json(Status.BadRequest, """{"error":"invalid_grant","error_description":"Session not active"}""")
        }.flatMap(keycloak =>
          tokensOf(keycloak).flatMap(tokens => tokens.current.value *> IO.sleep(300.seconds) *> tokens.current.value)
        )
      }
    ).assertEquals(Right("token-2"))
  }

  test("obtains a new token after a rejection of the kept one, and keeps a token another call has replaced") {
    FakeKeycloak.of(PartialFunction.empty).flatMap { keycloak =>
      tokensOf(keycloak).flatMap { tokens =>
        for {
          first  <- tokens.current.value
          _      <- tokens.reject("token-1")
          second <- tokens.current.value
          _      <- tokens.reject("token-1")
          third  <- tokens.current.value
        } yield (first, second, third)
      }
    }.assertEquals((Right("token-1"), Right("token-2"), Right("token-2")))
  }

  test("reports a refused sign-in with the explanation of Keycloak and never the secret") {
    FakeKeycloak.withTokens {
      case call if call.path.endsWith("/token") =>
        FakeKeycloak.json(
          Status.Unauthorized,
          """{"error":"unauthorized_client","error_description":"Invalid client or Invalid client credentials"}"""
        )
    }.flatMap(keycloak => tokensOf(keycloak).flatMap(_.current.value)).map { result =>
      assertEquals(
        result,
        Left(KeycloakError.SignInRefused(
          "main",
          401,
          KeycloakProblem(Some("Invalid client or Invalid client credentials"), Some("unauthorized_client"))
        ))
      )
      assert(result.left.forall(error => !error.message.contains("s3cret")), result.toString)
    }
  }

  test("signs in with the password grant of a user") {
    val password = AdminClientSettings(FakeKeycloak.base, username = Some("admin"), password = Some(Secret("pw")))
    FakeKeycloak.of(PartialFunction.empty).flatMap(keycloak =>
      tokensOf(keycloak, password).flatMap(_.current.value) *> keycloak.requests
    )
      .map(calls => assertEquals(calls.map(_.body), List("grant_type=password&client_id=admin-cli&username=admin&password=pw")))
  }

  test("does not show a token in toString") {
    assertEquals(AdminToken("secret-token", 1.second, Some("secret-refresh"), 2.seconds).toString.contains("secret"), false)
  }
}
