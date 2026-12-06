package dev.coilix.security

/**
 * A user on whom the [[dev.coilix.security.AccessPolicy]] decides: its roles, with their composites and permissions, and
 * the permissions granted to it beyond its roles.
 *
 * The type of the application's user extends it, and its [[dev.coilix.security.PrincipalMapper]] fills it once per
 * request, also with what depends on the request, such as the roles in the organization chosen by a header:
 *
 * ```scala
 * case class ShopUser(account: Account, roles: Set[Role], grants: Set[Permission]) extends SecuredUser
 * ```
 *
 * An operation that takes no such user is decided on the principal, as a [[dev.coilix.security.PrincipalUser]].
 */
trait SecuredUser {

  /** The roles of the application the user has; their composites count too. */
  def roles: Set[Role]

  /** The permissions the user has beyond those of its roles, none by default. */
  def grants: Set[Permission] = Set.empty
}
