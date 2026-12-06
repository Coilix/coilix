package dev.coilix.security

/**
 * The roles of the application by their name, with the roles and permissions each grants through its composites,
 * computed once at startup from the [[dev.coilix.security.RoleCatalog]] beans.
 *
 * Role names of a principal that no role of the application has, such as default roles of the identity provider, are left
 * out.
 *
 * @param roles
 *   the roles by name
 */
case class PermissionIndex(roles: Map[String, Role]) {

  /** The roles of the application the principal has directly, by the names of its roles. */
  def rolesOf(principal: Principal): Set[Role] = principal.roles.flatMap(roles.get)

  /** The principal as a [[dev.coilix.security.SecuredUser]] with the roles of the application it has. */
  def userOf(principal: Principal): PrincipalUser = PrincipalUser(principal, rolesOf(principal))

  /** The roles with every role their composites grant. */
  def effectiveRoles(granted: Set[Role]): Set[Role] = closure(granted.toList, Set.empty)

  /** The permissions the roles grant, with those of their composites. */
  def permissionsOf(granted: Set[Role]): Set[Permission] = effectiveRoles(granted).flatMap(_.permissions)

  private def closure(pending: List[Role], done: Set[Role]): Set[Role] =
    pending match {
      case Nil                                 => done
      case role :: rest if done.contains(role) => closure(rest, done)
      case role :: rest                        => closure(role.composites.toList ++ rest, done + role)
    }
}

/** Building the index. */
object PermissionIndex {

  /**
   * The index of the roles of the catalogs.
   *
   * @return
   *   the index, or the names that two different roles share
   */
  def of(catalogs: List[RoleCatalog]): Either[String, PermissionIndex] = {
    val all        = catalogs.flatMap(_.roles).distinct
    val duplicates = all.groupBy(_.name).collect { case (name, same) if same.size > 1 => name }
    Either.cond(duplicates.isEmpty, PermissionIndex(all.map(role => role.name -> role).toMap), described(duplicates))
  }

  private def described(duplicates: Iterable[String]): String =
    s"Several roles have the same name: ${duplicates.toList.sorted.mkString(", ")}"
}
