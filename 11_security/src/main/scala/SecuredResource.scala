package dev.coilix.security

/**
 * A kind of data or operation that permissions are granted on, such as agreements; an application declares each as an object
 * with its permissions:
 *
 * ```scala
 * object Orders extends SecuredResource("order") {
 *   val Read: Permission = permission("read")
 *   val Refund: Permission = permission("refund")
 * }
 * ```
 *
 * @param key
 *   the stable name of the resource, used in permissions and errors
 */
abstract class SecuredResource(val key: String) {

  /** The permission to do `action` on this resource. */
  protected def permission(action: String): Permission = Permission(key, action)
}
