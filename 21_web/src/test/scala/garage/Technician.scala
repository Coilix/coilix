package dev.coilix.web
package garage

import dev.coilix.security.Permission
import dev.coilix.security.Role
import dev.coilix.security.SecuredUser

/** The user of the garage application, made from the principal by [[dev.coilix.web.garage.Technicians]]. */
case class Technician(name: String, senior: Boolean, bay: Option[String], roles: Set[Role], override val grants: Set[Permission])
    extends SecuredUser
