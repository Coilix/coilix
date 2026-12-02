package dev.coilix.keycloak.admin

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.FederatedIdentity
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.Role
import dev.coilix.keycloak.admin.model.RoleChange
import dev.coilix.keycloak.admin.model.RoleId
import dev.coilix.keycloak.admin.model.UserId
import munit.CatsEffectSuite
import org.http4s.Status
import scala.concurrent.duration.DurationInt

/**
 * Checks that every operation of the services reaches the endpoint of the Admin API of Keycloak 26 with the method, path, query,
 * body and content type of its OpenAPI specification.
 */
final class AdminRoutesTest extends CatsEffectSuite {

  private final case class Route(
    name:     String,
    call: RealmApi => EitherT[IO, KeycloakError, ?],
    expected: (String, String, String, String, Option[String]),
    answer:   String = "[]"
  )

  private val user  = UserId("u1")
  private val c1    = ClientUuid("c1")
  private val clerk = Role(RoleId("r1"), "clerk")
  private val role  = """{"id":"r1","name":"clerk"}"""
  private val json  = Some("application/json")
  private val roles = """[{"id":"r1","name":"clerk","composite":false,"clientRole":false,"attributes":{}}]"""

  private val routes: List[Route] = List(
    Route(
      "count users with filters only",
      _.users.count(UserQuery(email = Some("a@b.c"), briefRepresentation = Some(true))),
      ("GET", "/admin/realms/shop/users/count", "email=a%40b.c", "", None),
      "3"
    ),
    Route(
      "read a user with its profile",
      _.users.get(user, profileMetadata = true),
      ("GET", "/admin/realms/shop/users/u1", "userProfileMetadata=true", "", None),
      """{"id":"u1","username":"ann"}"""
    ),
    Route("delete a user", _.users.delete(user), ("DELETE", "/admin/realms/shop/users/u1", "", "", None)),
    Route(
      "send the verification e-mail",
      _.users.sendVerifyEmail(user, Some("shop-ui"), Some("https://shop.example.com/"), Some(10.minutes)),
      (
        "PUT",
        "/admin/realms/shop/users/u1/send-verify-email",
        "client_id=shop-ui&redirect_uri=https%3A//shop.example.com/&lifespan=600",
        "",
        None
      )
    ),
    Route("read the sessions", _.users.sessions(user), ("GET", "/admin/realms/shop/users/u1/sessions", "", "", None)),
    Route("read the credentials", _.users.credentials(user), ("GET", "/admin/realms/shop/users/u1/credentials", "", "", None)),
    Route(
      "delete a credential",
      _.users.deleteCredential(user, "cr1"),
      ("DELETE", "/admin/realms/shop/users/u1/credentials/cr1", "", "", None)
    ),
    Route(
      "label a credential with plain text",
      _.users.labelCredential(user, "cr1", "Yubikey 5"),
      ("PUT", "/admin/realms/shop/users/u1/credentials/cr1/userLabel", "", "Yubikey 5", Some("text/plain"))
    ),
    Route(
      "read the linked identities",
      _.users.federatedIdentities(user),
      ("GET", "/admin/realms/shop/users/u1/federated-identity", "", "", None)
    ),
    Route(
      "link an identity",
      _.users.linkIdentity(user, FederatedIdentity("google", "g-123", "ann@gmail.com")),
      (
        "POST",
        "/admin/realms/shop/users/u1/federated-identity/google",
        "",
        """{"identityProvider":"google","userId":"g-123","userName":"ann@gmail.com"}""",
        json
      )
    ),
    Route(
      "unlink an identity",
      _.users.unlinkIdentity(user, "google"),
      ("DELETE", "/admin/realms/shop/users/u1/federated-identity/google", "", "", None)
    ),
    Route(
      "read the groups of a user",
      _.users.groups(user, Some("parts"), Page.of(0, 20), brief = false),
      ("GET", "/admin/realms/shop/users/u1/groups", "search=parts&briefRepresentation=false&first=0&max=20", "", None)
    ),
    Route(
      "leave a group",
      _.users.leaveGroup(user, GroupId("g1")),
      ("DELETE", "/admin/realms/shop/users/u1/groups/g1", "", "", None)
    ),
    Route(
      "read all role mappings",
      _.users.roles(user).all,
      ("GET", "/admin/realms/shop/users/u1/role-mappings", "", "", None),
      "{}"
    ),
    Route(
      "read the realm roles granted",
      _.users.roles(user).realmRoles,
      ("GET", "/admin/realms/shop/users/u1/role-mappings/realm", "", "", None)
    ),
    Route(
      "read the effective realm roles in full",
      _.users.roles(user).effectiveRealmRoles(brief = false),
      ("GET", "/admin/realms/shop/users/u1/role-mappings/realm/composite", "briefRepresentation=false", "", None)
    ),
    Route(
      "read the realm roles that can be granted",
      _.users.roles(user).availableRealmRoles,
      ("GET", "/admin/realms/shop/users/u1/role-mappings/realm/available", "", "", None)
    ),
    Route(
      "revoke realm roles",
      _.users.roles(user).revokeRealm(List(clerk)),
      ("DELETE", "/admin/realms/shop/users/u1/role-mappings/realm", "", roles, json)
    ),
    Route(
      "read the client roles granted",
      _.users.roles(user).clientRoles(c1),
      ("GET", "/admin/realms/shop/users/u1/role-mappings/clients/c1", "", "", None)
    ),
    Route(
      "read the effective client roles",
      _.users.roles(user).effectiveClientRoles(c1),
      ("GET", "/admin/realms/shop/users/u1/role-mappings/clients/c1/composite", "briefRepresentation=true", "", None)
    ),
    Route(
      "read the client roles that can be granted",
      _.users.roles(user).availableClientRoles(c1),
      ("GET", "/admin/realms/shop/users/u1/role-mappings/clients/c1/available", "", "", None)
    ),
    Route(
      "revoke client roles",
      _.users.roles(user).revokeClient(c1, List(clerk)),
      ("DELETE", "/admin/realms/shop/users/u1/role-mappings/clients/c1", "", roles, json)
    ),
    Route("delete a realm role", _.roles.delete("clerk"), ("DELETE", "/admin/realms/shop/roles/clerk", "", "", None)),
    Route(
      "read the composites",
      _.roles.composites("manager"),
      ("GET", "/admin/realms/shop/roles/manager/composites", "", "", None)
    ),
    Route(
      "read the realm composites",
      _.roles.realmComposites("manager"),
      ("GET", "/admin/realms/shop/roles/manager/composites/realm", "", "", None)
    ),
    Route(
      "read the client composites",
      _.roles.clientComposites("manager", c1),
      ("GET", "/admin/realms/shop/roles/manager/composites/clients/c1", "", "", None)
    ),
    Route(
      "remove composites",
      _.roles.removeComposites("manager", List(clerk)),
      ("DELETE", "/admin/realms/shop/roles/manager/composites", "", roles, json)
    ),
    Route(
      "read the users of a role",
      _.roles.users("clerk", Page.of(10, 5)),
      ("GET", "/admin/realms/shop/roles/clerk/users", "briefRepresentation=true&first=10&max=5", "", None)
    ),
    Route(
      "read the groups of a role",
      _.roles.groups("clerk", brief = false),
      ("GET", "/admin/realms/shop/roles/clerk/groups", "briefRepresentation=false", "", None)
    ),
    Route(
      "read a client role",
      _.clientRoles(c1).get("refund"),
      ("GET", "/admin/realms/shop/clients/c1/roles/refund", "", "", None),
      role
    ),
    Route("read a role by id", _.rolesById.get(RoleId("r1")), ("GET", "/admin/realms/shop/roles-by-id/r1", "", "", None), role),
    Route(
      "change a role by id",
      _.rolesById.update(RoleId("r1"), RoleChange(name = Some("cashier"))),
      ("PUT", "/admin/realms/shop/roles-by-id/r1", "", """{"name":"cashier"}""", json)
    ),
    Route(
      "read the composites of a role by id",
      _.rolesById.composites(RoleId("r2"), Some("cl"), Page.of(0, 10)),
      ("GET", "/admin/realms/shop/roles-by-id/r2/composites", "search=cl&first=0&max=10", "", None)
    ),
    Route(
      "add composites by id",
      _.rolesById.addComposites(RoleId("r2"), List(clerk)),
      ("POST", "/admin/realms/shop/roles-by-id/r2/composites", "", roles, json)
    ),
    Route(
      "remove composites by id",
      _.rolesById.removeComposites(RoleId("r2"), List(clerk)),
      ("DELETE", "/admin/realms/shop/roles-by-id/r2/composites", "", roles, json)
    )
  )

  routes.foreach { route =>
    test(s"${route.name}: ${route.expected._1} ${route.expected._2}") {
      FakeKeycloak.of {
        case call if call.method == "GET" => FakeKeycloak.json(Status.Ok, route.answer)
        case _                            => FakeKeycloak.noContent
      }.flatMap(keycloak => keycloak.admin.flatMap(admin => route.call(admin.realm("shop")).value).product(keycloak.adminRequests))
        .map { (result, recorded) =>
          assert(result.isRight, result.toString)
          assertEquals(
            recorded.map(call => (call.method, call.path, call.query, call.body, call.contentType)),
            List(route.expected)
          )
        }
    }
  }

  test("reads several roles by name one call each and stops at the first missing one") {
    FakeKeycloak.of {
      case call if call.path.endsWith("/roles/clerk")   => FakeKeycloak.json(Status.Ok, role)
      case call if call.path.endsWith("/roles/manager") => FakeKeycloak.json(Status.NotFound, """{"error":"Could not find role"}""")
    }.flatMap(keycloak =>
      keycloak.admin.flatMap(_.realm("shop").roles.getAll(List(
        "clerk",
        "manager",
        "cashier"
      )).value).product(keycloak.adminRequests)
    )
      .map { (result, recorded) =>
        assertEquals(
          result.left.map(error => (error.code, error.arguments("reason"))),
          Left("keycloak.not-found" -> "Could not find role")
        )
        assertEquals(recorded.map(_.path.split('/').last), List("clerk", "manager"))
      }
  }

  test("fails the stream of users with the error of a page") {
    FakeKeycloak.of {
      case call if call.path.endsWith("/users") => FakeKeycloak.json(Status.Forbidden, """{"error":"unknown_error"}""")
    }
      .flatMap(_.admin.flatMap(_.realm("shop").users.stream().compile.toList.attempt))
      .map(result =>
        assertEquals(
          result.left.map { case failure: KeycloakException => failure.error.code; case other => other.toString },
          Left("keycloak.forbidden")
        )
      )
  }
}
