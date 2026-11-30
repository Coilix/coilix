package dev.coilix.security

import dev.coilix.security.shop.Orders
import dev.coilix.security.shop.ShopRole
import munit.FunSuite

final class PermissionIndexTest extends FunSuite {

  private val index = PermissionIndex.of(List(RoleCatalog(ShopRole.values.toList))).fold(fail(_), identity)

  test("finds the realm roles of a principal by name and leaves unknown names out") {
    val principal = Principal("u-1", "ann", realmRoles = Set("clerk", "offline_access"))
    assertEquals(index.rolesOf(principal, None), Set[Role](ShopRole.Clerk))
  }

  test("finds the client roles only for the client of the application") {
    val principal = Principal("u-2", "bob", clientRoles = Map("shop-app" -> Set("auditor"), "other-app" -> Set("clerk")))
    assertEquals(index.rolesOf(principal, Some("shop-app")), Set[Role](ShopRole.Auditor))
    assertEquals(index.rolesOf(principal, None), Set.empty[Role])
  }

  test("grants the roles and permissions of composites") {
    assertEquals(index.effectiveRoles(Set(ShopRole.Manager)), Set[Role](ShopRole.Manager, ShopRole.Clerk))
    assertEquals(index.permissionsOf(Set(ShopRole.Manager)), Set(Orders.Read, Orders.Refund))
  }

  test("refuses two roles of the same source with the same name") {
    val twin = new Role {
      override def name: String = "clerk"
    }
    assertEquals(
      PermissionIndex.of(List(RoleCatalog(ShopRole.values.toList), RoleCatalog(List(twin)))),
      Left("Several roles have the same name: clerk (Realm)")
    )
  }
}
