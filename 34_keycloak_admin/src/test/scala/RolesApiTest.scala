package dev.coilix.keycloak.admin

import cats.syntax.all.*
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.NewRole
import dev.coilix.keycloak.admin.model.Role
import dev.coilix.keycloak.admin.model.RoleChange
import dev.coilix.keycloak.admin.model.RoleComposites
import dev.coilix.keycloak.admin.model.RoleId
import munit.CatsEffectSuite
import org.http4s.Status

final class RolesApiTest extends CatsEffectSuite {

  test("serves realm roles and client roles with the same operations at their own paths") {
    FakeKeycloak.of { case call if call.method != "GET" => FakeKeycloak.noContent }.flatMap { keycloak =>
      keycloak.admin.flatMap { admin =>
        val shop = admin.realm("shop")
        (shop.roles.create(NewRole("clerk", Some("Serves the counter"))) *>
          shop.clientRoles(ClientUuid("c1")).update("refund", RoleChange(description = Some("Refunds orders"))) *>
          shop.rolesById.delete(RoleId("r9"))).value
      } *> keycloak.adminRequests
    }.map { recorded =>
      assertEquals(
        recorded.map(call => (call.method, call.path, call.body)),
        List(
          ("POST", "/admin/realms/shop/roles", """{"name":"clerk","description":"Serves the counter","attributes":{}}"""),
          ("PUT", "/admin/realms/shop/clients/c1/roles/refund", """{"description":"Refunds orders"}"""),
          ("DELETE", "/admin/realms/shop/roles-by-id/r9", "")
        )
      )
    }
  }

  test("reads a composite role with its composites and lists roles by search and page") {
    val manager =
      """{"id":"r2","name":"manager","composite":true,"composites":{"realm":["clerk"],"client":{"orders":["refund"]}}}"""
    FakeKeycloak.of {
      case call if call.path.endsWith("/roles/manager") => FakeKeycloak.json(Status.Ok, manager)
      case call if call.path.endsWith("/roles")         => FakeKeycloak.json(Status.Ok, s"[$manager]")
    }.flatMap { keycloak =>
      keycloak.admin.flatMap { admin =>
        val roles = admin.realm("shop").roles
        (roles.get("manager"), roles.list(Some("man"), Page.of(0, 5), brief = false)).tupled.value
      }.product(keycloak.adminRequests)
    }.map { (found, recorded) =>
      assertEquals(found.map(_._1.composites), Right(Some(RoleComposites(List("clerk"), Map("orders" -> List("refund"))))))
      assertEquals(recorded.map(_.query).last, "search=man&briefRepresentation=false&first=0&max=5")
    }
  }

  test("adds composites as roles read from Keycloak") {
    FakeKeycloak.of { case call if call.method == "POST" => FakeKeycloak.noContent }.flatMap { keycloak =>
      keycloak.admin.flatMap(_.realm("shop").roles.addComposites("manager", List(Role(RoleId("r1"), "clerk"))).value) *>
        keycloak.adminRequests
    }.map(recorded => assertEquals(recorded.map(_.path), List("/admin/realms/shop/roles/manager/composites")))
  }
}
