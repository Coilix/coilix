package dev.coilix.security

import cats.effect.IO

/**
 * The default [[dev.coilix.security.AccessPolicy]]: a user has its roles with their composites, and the permissions of those
 * roles, its grants and what the [[dev.coilix.security.PermissionResolver]] adds, which is asked only when the rule requires
 * permissions.
 *
 * @param index
 *   the roles of the application
 * @param resolver
 *   the extra permissions of a user, if the application has a resolver
 */
case class DefaultAccessPolicy(index: PermissionIndex, resolver: Option[PermissionResolver]) extends AccessPolicy {

  override def decide(rule: AccessRule, user: Option[SecuredUser], context: AccessContext): IO[AccessDecision] =
    if (rule.public) IO.pure(AccessDecision.Granted)
    else user.fold(IO.pure(AccessDecision.Unauthenticated))(decided(rule, _, context))

  private def decided(rule: AccessRule, user: SecuredUser, context: AccessContext): IO[AccessDecision] = {
    val missingRoles = if (rule.roles.isEmpty || hasRole(rule.roles, user)) Set.empty[Role] else rule.roles
    missingPermissions(rule, user, context).map(missing => decision(missingRoles, missing))
  }

  private def decision(missingRoles: Set[Role], missingPermissions: Set[Permission]): AccessDecision =
    if (missingRoles.isEmpty && missingPermissions.isEmpty) AccessDecision.Granted
    else AccessDecision.Forbidden(missingRoles, missingPermissions)

  private def hasRole(required: Set[Role], user: SecuredUser): Boolean = index.effectiveRoles(user.roles).exists(required.contains)

  private def missingPermissions(rule: AccessRule, user: SecuredUser, context: AccessContext): IO[Set[Permission]] = {
    val own     = index.permissionsOf(user.roles) ++ user.grants
    val missing = rule.permissions.diff(own)
    if (missing.isEmpty) IO.pure(Set.empty)
    else resolver.fold(IO.pure(missing))(_.permissions(user, context).map(missing.diff))
  }
}
