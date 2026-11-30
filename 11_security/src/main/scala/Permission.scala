package dev.coilix.security

/**
 * The right to do an action on a [[dev.coilix.security.SecuredResource]], such as reading orders, created by the resource.
 *
 * @param resource
 *   the key of the resource
 * @param action
 *   the action
 */
case class Permission(resource: String, action: String) {

  /** The permission as `resource:action`, such as `order:read`. */
  override def toString: String = s"$resource:$action"
}
