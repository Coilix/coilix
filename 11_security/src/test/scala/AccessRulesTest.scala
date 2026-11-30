package dev.coilix.security

import dev.coilix.security.shop.Catalog
import dev.coilix.security.shop.OrderApi
import dev.coilix.security.shop.Orders
import dev.coilix.security.shop.ShopRole
import munit.FunSuite

final class AccessRulesTest extends FunSuite {

  private val rules = AccessRules.of[OrderApi]

  test("gives methods without annotations the rule of their type") {
    assertEquals(rules("find"), AccessRule(roles = Set(ShopRole.Clerk)))
    assertEquals(AccessRules.ofType[OrderApi], AccessRule(roles = Set(ShopRole.Clerk)))
  }

  test("keeps the roles of the type for a method that only requires permissions") {
    assertEquals(rules("refund"), AccessRule(roles = Set(ShopRole.Clerk), permissions = Set(Orders.Refund)))
  }

  test("replaces the roles of the type with the roles of the method") {
    assertEquals(rules("report"), AccessRule(roles = Set(ShopRole.Manager, ShopRole.Auditor)))
  }

  test("makes a public method public whatever its type requires") {
    assertEquals(rules("opening").public, true)
  }

  test("does not make a method public through its type when it has requirements of its own") {
    val catalog = AccessRules.of[Catalog]
    assertEquals(catalog("browse"), AccessRule.open)
    assertEquals(catalog("orders"), AccessRule(permissions = Set(Orders.Read)))
  }

  test("requires only a principal for a type without annotations") {
    assertEquals(AccessRules.ofType[Runnable], AccessRule.authenticated)
  }

  test("accepts only roles and permissions as objects, not names") {
    val errors = compileErrors(
      """
      trait Misspelt {
        @RolesAllowed("clerk")
        def find(): Unit
      }
      """
    )
    assert(errors.contains("Found:    (\"clerk\" : String)"), errors)
  }
}
