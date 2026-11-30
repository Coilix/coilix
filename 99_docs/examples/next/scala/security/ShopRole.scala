package com.example
package security

import dev.coilix.security.Permission
import dev.coilix.security.Role

enum ShopRole(override val name: String, override val permissions: Set[Permission], override val composites: Set[Role])
    extends Role {
  case Clerk extends ShopRole("clerk", Set(Orders.Read), Set.empty)

  case Manager extends ShopRole("manager", Set(Orders.Refund), Set(ShopRole.Clerk))
}
