package dev.coilix.security
package shop

/** The roles of the test shop: a clerk reads, a manager also refunds, and an auditor reads. */
enum ShopRole(
  override val name:        String,
  override val permissions: Set[Permission],
  override val composites:  Set[Role]
) extends Role {
  case Clerk extends ShopRole("clerk", Set(Orders.Read), Set.empty)

  case Manager extends ShopRole("manager", Set(Orders.Refund), Set(ShopRole.Clerk))

  case Auditor extends ShopRole("auditor", Set(Orders.Read), Set.empty)
}
