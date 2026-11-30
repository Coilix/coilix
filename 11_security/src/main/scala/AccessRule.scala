package dev.coilix.security

/**
 * What an operation requires, read from [[dev.coilix.security.Public]], [[dev.coilix.security.RolesAllowed]] and
 * [[dev.coilix.security.Requires]] by [[dev.coilix.security.AccessRules]].
 *
 * Without annotations an operation requires only a principal: access is denied by default.
 *
 * @param public
 *   whether the operation needs no principal at all
 * @param roles
 *   the roles of which the principal needs at least one, none when any principal may
 * @param permissions
 *   the permissions the principal needs, all of them
 */
case class AccessRule(public: Boolean = false, roles: Set[Role] = Set.empty, permissions: Set[Permission] = Set.empty)

/** Common rules. */
object AccessRule {

  /** Any principal, the rule of an operation without annotations. */
  val authenticated: AccessRule = AccessRule()

  /** No principal needed. */
  val open: AccessRule = AccessRule(public = true)
}
