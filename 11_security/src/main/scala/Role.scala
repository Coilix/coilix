package dev.coilix.security

/**
 * A role of the application, declared as code, usually as a case object, so that access annotations name it as an object
 * and a misspelt role does not compile.
 *
 * A role grants its [[dev.coilix.security.Role.permissions]] and everything its
 * [[dev.coilix.security.Role.composites]] grant. A user has a role when the identity provider lists its
 * [[dev.coilix.security.Role.name]] in the roles of its [[dev.coilix.security.Role.source]]:
 *
 * ```scala
 * enum ShopRole(override val name: String, override val permissions: Set[Permission]) extends Role {
 *   case Clerk extends ShopRole("clerk", Set(Orders.Read))
 *   case Manager extends ShopRole("manager", Set(Orders.Read, Orders.Refund))
 * }
 * ```
 */
trait Role {

  /** The name of the role in the identity provider. */
  def name: String

  /** Where the identity provider keeps the role, the realm by default. */
  def source: RoleSource = RoleSource.Realm

  /** The permissions the role grants by itself. */
  def permissions: Set[Permission] = Set.empty

  /** The roles whose permissions this role also grants. */
  def composites: Set[Role] = Set.empty
}
