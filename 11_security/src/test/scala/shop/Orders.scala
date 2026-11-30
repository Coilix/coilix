package dev.coilix.security
package shop

/** The orders of the test shop. */
object Orders extends SecuredResource("order") {
  val Read: Permission = permission("read")

  val Refund: Permission = permission("refund")
}
