package dev.coilix.security

/**
 * The roles of the application by their name and source, with the roles and permissions each grants through its composites,
 * computed once at startup from the [[dev.coilix.security.RoleCatalog]] beans.
 *
 * Role names of a principal that no role of the application has, such as the default roles of Keycloak, are left out.
 *
 * @param roles
 *   the roles by source and name
 */
case class PermissionIndex(roles: Map[(RoleSource, String), Role]) {

  /** The roles the principal has directly, from its realm roles and the roles of the client `clientId`. */
  def rolesOf(principal: Principal, clientId: Option[String]): Set[Role] =
    named(RoleSource.Realm, principal.realmRoles) ++
      clientId.fold(Set.empty[Role])(id => named(RoleSource.Client, principal.rolesOf(id)))

  /** The roles with every role their composites grant. */
  def effectiveRoles(granted: Set[Role]): Set[Role] = closure(granted.toList, Set.empty)

  /** The permissions the roles grant, with those of their composites. */
  def permissionsOf(granted: Set[Role]): Set[Permission] = effectiveRoles(granted).flatMap(_.permissions)

  private def named(source: RoleSource, names: Set[String]): Set[Role] = names.flatMap(name => roles.get((source, name)))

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
   *   the index, or the names that two different roles of the same source share
   */
  def of(catalogs: List[RoleCatalog]): Either[String, PermissionIndex] = {
    val all        = catalogs.flatMap(_.roles).distinct
    val duplicates = all.groupBy(role => (role.source, role.name)).collect { case (key, same) if same.size > 1 => key }
    Either.cond(duplicates.isEmpty, PermissionIndex(all.map(role => (role.source, role.name) -> role).toMap), described(duplicates))
  }

  private def described(duplicates: Iterable[(RoleSource, String)]): String =
    s"Several roles have the same name: ${duplicates.map((source, name) => s"$name ($source)").toList.sorted.mkString(", ")}"
}
