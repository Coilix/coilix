package dev.coilix.security

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.security.shop.Orders
import dev.coilix.security.shop.ShopRole
import munit.CatsEffectSuite

final class DefaultAccessPolicyTest extends CatsEffectSuite {

  private val index = PermissionIndex.of(List(RoleCatalog(ShopRole.values.toList))).fold(fail(_), identity)

  private val policy = DefaultAccessPolicy(index, None)

  private val clerk = index.userOf(Principal("u-1", "ann", roles = Set("clerk")))

  private val manager = index.userOf(Principal("u-2", "bob", roles = Set("manager")))

  private val nobody = AccessContext()

  test("grants a public operation without a principal") {
    policy.decide(AccessRule.open, None, nobody).assertEquals(AccessDecision.Granted)
  }

  test("denies every other operation without a principal") {
    policy.decide(AccessRule.authenticated, None, nobody).assertEquals(AccessDecision.Unauthenticated)
  }

  test("grants an operation to a principal with one of its roles, also through a composite") {
    val rule = AccessRule(roles = Set(ShopRole.Clerk))
    (policy.decide(rule, Some(clerk), nobody), policy.decide(rule, Some(manager), nobody)).tupled
      .assertEquals((AccessDecision.Granted, AccessDecision.Granted))
  }

  test("forbids an operation with the missing roles and permissions") {
    val rule = AccessRule(roles = Set(ShopRole.Manager), permissions = Set(Orders.Refund))
    policy
      .decide(rule, Some(clerk), nobody)
      .assertEquals(AccessDecision.Forbidden(Set(ShopRole.Manager), Set(Orders.Refund)))
  }

  test("grants the permissions a user of the application carries beyond its roles") {
    val auditor = new SecuredUser {
      override def roles:  Set[Role]       = Set(ShopRole.Clerk)
      override def grants: Set[Permission] = Set(Orders.Refund)
    }
    policy.decide(
      AccessRule(permissions = Set(Orders.Read, Orders.Refund)),
      Some(auditor),
      nobody
    ).assertEquals(AccessDecision.Granted)
  }

  test("asks the permission resolver with the context of the request for permissions the user lacks") {
    val organizations = new PermissionResolver {
      override def permissions(user: SecuredUser, context: AccessContext): IO[Set[Permission]] =
        IO.pure(if (context.attribute("x-organization").contains("north")) Set(Orders.Refund) else Set.empty)
    }
    val scoped        = DefaultAccessPolicy(index, Some(organizations))
    val rule          = AccessRule(permissions = Set(Orders.Refund))
    (
      scoped.decide(rule, Some(clerk), AccessContext(Map("x-organization" -> "north"))),
      scoped.decide(rule, Some(clerk), AccessContext(Map("x-organization" -> "south")))
    ).tupled.assertEquals((AccessDecision.Granted, AccessDecision.Forbidden(Set.empty, Set(Orders.Refund))))
  }

  test("refuses every credentials without an identity module") {
    NoAuthenticator().authenticate(BearerToken("secret")).value.map { result =>
      assert(result.isLeft)
      assertEquals(BearerToken("secret").toString, "BearerToken(***)")
    }
  }
}
