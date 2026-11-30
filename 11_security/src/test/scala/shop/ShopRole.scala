package dev.coilix.security
package shop

/** The roles of the test shop: a clerk reads, a manager also refunds, and an auditor is a client role. */
enum ShopRole(
  override val name:        String,
  override val source:      RoleSource,
  override val permissions: Set[Permission],
  override val composites:  Set[Role]
) extends Role {
  case Clerk extends ShopRole("clerk", RoleSource.Realm, Set(Orders.Read), Set.empty)

  case Manager extends ShopRole("manager", RoleSource.Realm, Set(Orders.Refund), Set(ShopRole.Clerk))

  case Auditor extends ShopRole("auditor", RoleSource.Client, Set(Orders.Read), Set.empty)
}
