package dev.coilix.demo
package workshop

import dev.coilix.security.Permission
import dev.coilix.security.Role
import dev.coilix.security.SecuredUser

/**
 * A member of the workshop staff, as the endpoints of the service board receive the user of a request and decide their
 * access rules on it.
 *
 * @param name
 *   the name to show
 * @param roles
 *   the workshop roles of the member
 * @param grants
 *   the permissions of the member beyond its roles, such as closing jobs for a shift lead
 */
case class WorkshopStaff(name: String, roles: Set[Role], override val grants: Set[Permission]) extends SecuredUser {

  /** Whether the member leads the mechanics. */
  def foreman: Boolean = roles.contains(WorkshopRole.Foreman)
}
