package dev.coilix.security

import dev.coilix.security.shop.Orders
import dev.coilix.security.shop.ShopRole
import munit.FunSuite

final class PermissionIndexTest extends FunSuite {

  private val index = PermissionIndex.of(List(RoleCatalog(ShopRole.values.toList))).fold(fail(_), identity)

  test("finds the roles of a principal by name and leaves unknown names out") {
    val principal = Principal("u-1", "ann", roles = Set("clerk", "auditor", "offline_access"))
    assertEquals(index.rolesOf(principal), Set[Role](ShopRole.Clerk, ShopRole.Auditor))
  }

  test("grants the roles and permissions of composites") {
    assertEquals(index.effectiveRoles(Set(ShopRole.Manager)), Set[Role](ShopRole.Manager, ShopRole.Clerk))
    assertEquals(index.permissionsOf(Set(ShopRole.Manager)), Set(Orders.Read, Orders.Refund))
  }

  test("refuses two roles with the same name") {
    val twin = new Role {
      override def name: String = "clerk"
    }
    assertEquals(
      PermissionIndex.of(List(RoleCatalog(ShopRole.values.toList), RoleCatalog(List(twin)))),
      Left("Several roles have the same name: clerk")
    )
  }
}
