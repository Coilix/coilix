package dev.coilix.keycloak.admin

import cats.effect.IO
import cats.effect.Ref
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.KeycloakMetrics
import dev.coilix.metrics.MetricHistogram
import java.net.ConnectException
import munit.CatsEffectSuite
import org.http4s.Response
import org.http4s.Status
import org.http4s.Uri
import org.http4s.client.Client

final class HttpKeycloakAdminClientTest extends CatsEffectSuite {

  private val users = AdminPath.realm("shop") / "users"

  private val countUsers = AdminRequest.read[Int](AdminMethod.Get, users / "count")

  test("encodes each path value as one segment and names the operation by its template") {
    FakeKeycloak.of { case call if call.path.contains("/roles/") => FakeKeycloak.json(Status.Ok, """{"id":"r1","name":"a/b c"}""") }
      .flatMap { keycloak =>
        keycloak.admin.flatMap(_.realm("shop").roles.get("a/b c").value) *> keycloak.adminRequests
      }
      .map(calls => assertEquals(calls.map(_.path), List("/admin/realms/shop/roles/a%2Fb%20c")))
  }

  test("times the token and Admin API requests by client, operation template and status") {
    FakeKeycloak.of { case call if call.path.endsWith("/count") => FakeKeycloak.json(Status.Ok, "7") }.flatMap { keycloak =>
      Ref.of[IO, List[String]](Nil).flatMap { seen =>
        val histogram: MetricHistogram = (_, tags) => seen.update(_ :+ tags.map(_._2).mkString(" | "))
        val metrics  = KeycloakMetrics(KeycloakMetrics.none.tokens, histogram)
        val base     = Uri.unsafeFromString(FakeKeycloak.base)
        val settings = AdminClientSettings(FakeKeycloak.base, clientSecret = Some(Secret("s3cret")))
        IO.fromEither(settings.grant.leftMap(IllegalArgumentException(_)))
          .flatMap(RefreshingAdminTokens.of("main", base, settings, _, keycloak.http, metrics))
          .flatMap(HttpKeycloakAdminClient("main", base, keycloak.http, _, metrics).send(countUsers).value) *> seen.get
      }
    }.map(lines =>
      assertEquals(
        lines,
        List(
          "main | POST /realms/{realm}/protocol/openid-connect/token | 200",
          "main | GET /admin/realms/{realm}/users/count | 200"
        )
      )
    )
  }

  test("refuses a path value that a server would resolve, without sending anything") {
    FakeKeycloak.of(PartialFunction.empty).flatMap { keycloak =>
      keycloak.admin.flatMap(_.realm("..").users.count().value).product(keycloak.requests)
    }.map { (result, calls) =>
      assertEquals(
        result,
        Left(
          KeycloakError.Rejected(
            AdminOperation(AdminMethod.Get, "/admin/realms/{realm}/users/count"),
            "the value '..' of realm cannot be sent as one path segment"
          )
        )
      )
      assertEquals(calls, Nil)
    }
  }

  test("sends a request once more with a new token after 401, and reports a second 401") {
    FakeKeycloak.of {
      case call if call.path.endsWith("/count") && call.token.contains("token-1") => FakeKeycloak.json(Status.Unauthorized, "")
      case call if call.path.endsWith("/count")                                   => FakeKeycloak.json(Status.Ok, "7")
    }.flatMap(keycloak => keycloak.admin.flatMap(_.send(countUsers).value).product(keycloak.requests))
      .map { (result, calls) =>
        assertEquals(result, Right(7))
        assertEquals(
          calls.map(call => call.path.split('/').last -> call.token),
          List(
            "token" -> None,
            "count" -> Some("token-1"),
            "token" -> None,
            "count" -> Some("token-2")
          )
        )
      }
  }

  test("reports 401 when the new token is refused too") {
    FakeKeycloak.of {
      case call if call.path.endsWith("/count") => FakeKeycloak.json(Status.Unauthorized, """{"error":"HTTP 401 Unauthorized"}""")
    }
      .flatMap(_.admin.flatMap(_.send(countUsers).value))
      .map(result => assertEquals(result.left.map(_.code), Left("coilix.keycloak.unauthorized")))
  }

  test("turns each status that is not a success into its error, with the explanation of Keycloak") {
    val statuses = List(400, 403, 404, 409, 503, 418)
    FakeKeycloak.of {
      case call if call.path.endsWith("/count") =>
        FakeKeycloak.json(
          Status.fromInt(call.query.stripPrefix("status=").toInt).getOrElse(Status.InternalServerError),
          """{"errorMessage":"no luck"}"""
        )
    }.flatMap(keycloak =>
      keycloak.admin.flatMap(admin =>
        statuses.traverse(status => admin.send(countUsers.withQuery("status" -> Some(status.toString))).value)
      )
    ).map { results =>
      assertEquals(
        results.map(_.left.map(error => (error.code, error.arguments("problem")))),
        List(
          Left("coilix.keycloak.invalid"           -> "no luck"),
          Left("coilix.keycloak.forbidden"         -> "no luck"),
          Left("coilix.keycloak.not.found"         -> "no luck"),
          Left("coilix.keycloak.conflict"          -> "no luck"),
          Left("coilix.keycloak.server.failure"    -> "no luck"),
          Left("coilix.keycloak.unexpected.status" -> "no luck")
        )
      )
      assertEquals(results.map(_.left.exists(_.retryable)), List(false, false, false, false, true, false))
    }
  }

  test("reports a call that gets no answer as unreachable") {
    val broken   = Client[IO](_ => Resource.raiseError[IO, Response[IO], Throwable](ConnectException("Connection refused")))
    val base     = Uri.unsafeFromString(FakeKeycloak.base)
    val settings = AdminClientSettings(FakeKeycloak.base, clientSecret = Some(Secret("s3cret")))
    IO.fromEither(settings.grant.leftMap(IllegalArgumentException(_)))
      .flatMap(RefreshingAdminTokens.of("main", base, settings, _, broken))
      .flatMap(tokens => HttpKeycloakAdminClient("main", base, broken, tokens).send(countUsers).value)
      .map(result => assertEquals(result.left.map(_.code), Left("coilix.keycloak.unreachable")))
  }

  test("reports a successful answer of the wrong shape with the path of the field") {
    FakeKeycloak.of { case call if call.path.endsWith("/count") => FakeKeycloak.json(Status.Ok, """{"count":"seven"}""") }
      .flatMap(_.admin.flatMap(_.send(countUsers).value))
      .map(result => assertEquals(result.left.map(_.code), Left("coilix.keycloak.unreadable")))
  }

  test("reads the id of a created resource from Location and reports a missing one") {
    FakeKeycloak.of {
      case call if call.method == "POST" && call.path.endsWith("/users") && call.body.contains("ann") =>
        FakeKeycloak.created(s"${FakeKeycloak.base}/admin/realms/shop/users/f%3Aldap%3A42")
      case call if call.method == "POST" && call.path.endsWith("/users")                              => FakeKeycloak.noContent
    }.flatMap(_.admin).flatMap { admin =>
      (
        admin.realm("shop").users.create(model.NewUser("ann")).value,
        admin.realm("shop").users.create(model.NewUser("bob")).value
      ).tupled
    }.map { (created, missing) =>
      assertEquals(created, Right(model.UserId("f:ldap:42")))
      assertEquals(missing.left.map(_.code), Left("coilix.keycloak.created.without.id"))
    }
  }

  test("leaves the fields of a change that are not set out of the body") {
    FakeKeycloak.of { case call if call.method == "PUT" => FakeKeycloak.noContent }
      .flatMap(keycloak =>
        keycloak.admin.flatMap(_.realm("shop").users.update(model.UserId("u1"), model.UserChange(firstName = Some("Ann"))).value) *>
          keycloak.adminRequests
      )
      .map(calls => assertEquals(calls.map(_.body), List("""{"firstName":"Ann"}""")))
  }
}
