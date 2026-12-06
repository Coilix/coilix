package dev.coilix.demo
package workshop

/**
 * A member of the workshop staff, as the endpoints of the service board receive the user of a request.
 *
 * @param name
 *   the name to show
 * @param foreman
 *   whether the member leads the mechanics
 */
case class WorkshopStaff(name: String, foreman: Boolean)
