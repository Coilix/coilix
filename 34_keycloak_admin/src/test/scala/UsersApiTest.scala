package dev.coilix.keycloak.admin

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.NewUser
import dev.coilix.keycloak.admin.model.PasswordCredential
import dev.coilix.keycloak.admin.model.RequiredActionAlias
import dev.coilix.keycloak.admin.model.Role
import dev.coilix.keycloak.admin.model.RoleId
import dev.coilix.keycloak.admin.model.UserId
import munit.CatsEffectSuite
import org.http4s.Status
import scala.concurrent.duration.DurationInt

final class UsersApiTest extends CatsEffectSuite {

  private val ann = """{"id":"u1","username":"ann","email":"ann@example.com","enabled":true,"createdTimestamp":1767225600000}"""

  private def calls(answer: PartialFunction[Recorded, IO[org.http4s.Response[IO]]])(use: UsersApi => IO[?]): IO[List[Recorded]] =
    FakeKeycloak.of(answer).flatMap(keycloak =>
      keycloak.admin.flatMap(admin => use(admin.realm("shop").users)) *> keycloak.adminRequests
    )

  test("creates a user with an initial password and leaves empty fields out") {
    calls { case call if call.method == "POST" => FakeKeycloak.created(s"${FakeKeycloak.base}/admin/realms/shop/users/u1") } {
      _.create(NewUser(
        "ann",
        email       = Some("ann@example.com"),
        credentials = List(PasswordCredential(Secret("pw"), temporary = true))
      )).value
    }.map { recorded =>
      assertEquals(recorded.map(call => call.method -> call.path), List("POST" -> "/admin/realms/shop/users"))
      assertEquals(
        recorded.map(_.body),
        List(
          """{"username":"ann","email":"ann@example.com","enabled":true,"emailVerified":false,"attributes":{},"credentials":[{"type":"password","value":"pw","temporary":true}],"groups":[],"requiredActions":[]}"""
        )
      )
    }
  }

  test("searches users by filters, attributes and page, and reads the users with defaults for missing fields") {
    FakeKeycloak.of { case call if call.path.endsWith("/users") => FakeKeycloak.json(Status.Ok, s"[$ann]") }.flatMap { keycloak =>
      keycloak.admin.flatMap(
        _.realm("shop").users.list(
          UserQuery(search = Some("an"), enabled = Some(true), attributes = Map("plant" -> "7", "dept" -> "parts")),
          Page.of(20, 10)
        ).value
      ).product(keycloak.adminRequests)
    }.map { (found, recorded) =>
      assertEquals(recorded.map(_.query), List("search=an&enabled=true&q=dept%3Aparts%20plant%3A7&first=20&max=10"))
      assertEquals(
        found.map(_.map(user => (user.id, user.username, user.emailVerified, user.attributes))),
        Right(List((UserId("u1"), "ann", false, Map.empty)))
      )
    }
  }

  test("finds a user by exact user name") {
    FakeKeycloak.of { case call if call.path.endsWith("/users") => FakeKeycloak.json(Status.Ok, s"[$ann]") }.flatMap { keycloak =>
      keycloak.admin.flatMap(_.realm("shop").users.find("Ann").value).product(keycloak.adminRequests)
    }.map { (found, recorded) =>
      assertEquals(found.map(_.map(_.id)), Right(Some(UserId("u1"))))
      assertEquals(recorded.map(_.query), List("username=Ann&exact=true"))
    }
  }

  test("streams all users page by page until a page is not full") {
    FakeKeycloak.of {
      case call if call.query.contains("first=0") => FakeKeycloak.json(Status.Ok, s"[$ann,$ann]")
      case call if call.query.contains("first=2") => FakeKeycloak.json(Status.Ok, s"[$ann]")
    }.flatMap { keycloak =>
      keycloak.admin.flatMap(_.realm("shop").users.stream(pageSize = 2).compile.count).product(keycloak.adminRequests)
    }.map { (count, recorded) =>
      assertEquals(count, 3L)
      assertEquals(recorded.map(_.query), List("first=0&max=2", "first=2&max=2"))
    }
  }

  test("sends the actions e-mail with the link parameters and the actions as body") {
    calls { case call if call.method == "PUT" => FakeKeycloak.noContent } {
      _.executeActionsEmail(
        UserId("u1"),
        List(RequiredActionAlias.UpdatePassword, RequiredActionAlias.VerifyEmail),
        clientId = Some("shop-ui"),
        lifespan = Some(1.hour)
      ).value
    }.map { recorded =>
      assertEquals(
        recorded.map(call => (call.path, call.query, call.body)),
        List(
          (
            "/admin/realms/shop/users/u1/execute-actions-email",
            "client_id=shop-ui&lifespan=3600",
            """["UPDATE_PASSWORD","VERIFY_EMAIL"]"""
          )
        )
      )
    }
  }

  test("resets a password, joins a group and ends the sessions at their endpoints") {
    calls { case call if Set("PUT", "POST").contains(call.method) => FakeKeycloak.noContent } { users =>
      (users.resetPassword(UserId("u1"), PasswordCredential(Secret("new"))) *> users.joinGroup(UserId("u1"), GroupId("g1")) *>
        users.logout(UserId("u1"))).value
    }.map { recorded =>
      assertEquals(
        recorded.map(call => call.method -> call.path),
        List(
          "PUT"  -> "/admin/realms/shop/users/u1/reset-password",
          "PUT"  -> "/admin/realms/shop/users/u1/groups/g1",
          "POST" -> "/admin/realms/shop/users/u1/logout"
        )
      )
      assertEquals(recorded.headOption.map(_.body), Some("""{"type":"password","value":"new","temporary":false}"""))
    }
  }

  test("grants realm and client roles as read from Keycloak") {
    val clerk = Role(RoleId("r1"), "clerk")
    calls { case call if call.method == "POST" => FakeKeycloak.noContent } { users =>
      (users.roles(UserId("u1")).grantRealm(List(clerk)) *>
        users.roles(UserId("u1")).grantClient(ClientUuid("c1"), List(clerk))).value
    }.map { recorded =>
      assertEquals(
        recorded.map(_.path),
        List(
          "/admin/realms/shop/users/u1/role-mappings/realm",
          "/admin/realms/shop/users/u1/role-mappings/clients/c1"
        )
      )
      assertEquals(
        recorded.map(_.body).distinct,
        List("""[{"id":"r1","name":"clerk","composite":false,"clientRole":false,"attributes":{}}]""")
      )
    }
  }

  test("reads the role mappings of a user") {
    val mappings =
      """{"realmMappings":[{"id":"r1","name":"clerk"}],"clientMappings":{"orders":{"id":"c1","client":"orders","mappings":[{"id":"r2","name":"refund","clientRole":true}]}}}"""
    FakeKeycloak.of { case call if call.path.endsWith("/role-mappings") => FakeKeycloak.json(Status.Ok, mappings) }
      .flatMap(_.admin.flatMap(_.realm("shop").users.roles(UserId("u1")).all.value))
      .map(found =>
        assertEquals(
          found.map(m => (m.realmMappings.map(_.name), m.clientMappings.view.mapValues(_.mappings.map(_.name)).toMap)),
          Right((List("clerk"), Map("orders" -> List("refund"))))
        )
      )
  }
}
