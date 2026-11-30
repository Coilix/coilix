package com.example
package security

import dev.coilix.security.Permission
import dev.coilix.security.SecuredResource

object Orders extends SecuredResource("order") {
  val Read: Permission = permission("read")

  val Refund: Permission = permission("refund")
}
