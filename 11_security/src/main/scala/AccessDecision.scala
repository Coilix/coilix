package dev.coilix.security

/** Whether a request may go on, from the [[dev.coilix.security.AccessPolicy]]. */
enum AccessDecision {

  /** The request may go on. */
  case Granted

  /** The request needs a principal and has none, such as `401` in HTTP. */
  case Unauthenticated

  /**
   * The principal lacks a role or a permission, such as `403` in HTTP.
   *
   * @param missingRoles
   *   the roles of which the principal has none, empty when the roles are not the reason
   * @param missingPermissions
   *   the required permissions the principal does not have
   */
  case Forbidden(missingRoles: Set[Role], missingPermissions: Set[Permission])

  /** Whether the request may go on. */
  def isGranted: Boolean = this == Granted
}
