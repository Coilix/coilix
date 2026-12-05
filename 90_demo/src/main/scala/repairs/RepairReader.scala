package dev.coilix.demo
package repairs

import dev.coilix.security.Principal

/**
 * The read-only context of the repair commands.
 *
 * @param principal
 *   who runs the command, `None` for the workshop itself
 */
case class RepairReader(principal: Option[Principal]) {

  /** Whether the command runs for a customer, who may only touch their own repair orders. */
  def customer: Option[String] = principal.filter(_.realmRoles.contains("customer")).map(_.id)
}
