package com.example
package security

import cats.syntax.all.*
import dev.coilix.security.AccessContext
import dev.coilix.security.AccessDecision
import dev.coilix.security.AccessPolicy
import dev.coilix.security.AccessRules
import dev.coilix.security.PermissionIndex
import dev.coilix.security.Principal
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

class OrderDeskAccessTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forApplication[SecurityApplication.type]

  private val rules = AccessRules.of[OrderDesk]

  private val clerk = Principal("u-1", "anna", roles = Set("clerk"))

  private val manager = Principal("u-2", "boris", roles = Set("manager"))

  coilixTest("a clerk finds orders but needs a manager to refund them") {
    val policy = bean[AccessPolicy]
    val users  = bean[PermissionIndex]
    (
      policy.decide(rules("find"), Some(users.userOf(clerk)), AccessContext()),
      policy.decide(rules("refund"), Some(users.userOf(clerk)), AccessContext()),
      policy.decide(rules("refund"), Some(users.userOf(manager)), AccessContext())
    ).tupled.map { (find, clerkRefund, managerRefund) =>
      assertEquals(find, AccessDecision.Granted)
      assertEquals(clerkRefund, AccessDecision.Forbidden(Set.empty, Set(Orders.Refund)))
      assertEquals(managerRefund, AccessDecision.Granted)
    }
  }

  coilixTest("anybody sees the opening hours, but nobody finds orders without signing in") {
    val policy = bean[AccessPolicy]
    (
      policy.decide(rules("openingHours"), None, AccessContext()),
      policy.decide(rules("find"), None, AccessContext())
    ).tupled.assertEquals((AccessDecision.Granted, AccessDecision.Unauthenticated))
  }
}
