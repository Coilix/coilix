package dev.coilix.web
package unmapped

import dev.coilix.security.Role
import dev.coilix.security.SecuredUser

/** A type of the application without a principal mapper. */
case class Badge(number: Int, roles: Set[Role]) extends SecuredUser
