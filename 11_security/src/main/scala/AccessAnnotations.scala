package dev.coilix.security

import scala.quoted.Expr

/**
 * The access annotations found on one symbol by [[dev.coilix.security.AccessRulesMacro]].
 *
 * @param public
 *   whether the symbol has [[dev.coilix.security.Public]]
 * @param roles
 *   the roles of its [[dev.coilix.security.RolesAllowed]], if it has one
 * @param permissions
 *   the permissions of its [[dev.coilix.security.Requires]], if it has one
 */
private[security] case class AccessAnnotations(
  public:      Boolean,
  roles:       Option[List[Expr[Role]]],
  permissions: Option[List[Expr[Permission]]]
)

/** The annotations of a symbol without any. */
private[security] object AccessAnnotations {

  val empty: AccessAnnotations = AccessAnnotations(public = false, None, None)
}
