package dev.coilix.security

import cats.effect.IO

/**
 * The default [[dev.coilix.security.AccessPolicy]]: roles come from the [[dev.coilix.security.PermissionIndex]], with their
 * composites, and permissions from the [[dev.coilix.security.PermissionResolver]], which is asked only when the rule
 * requires permissions.
 *
 * @param index
 *   the roles of the application
 * @param resolver
 *   the permissions of a principal
 * @param clientId
 *   the client whose roles count, from `coilix.security.client-id`
 */
case class DefaultAccessPolicy(index: PermissionIndex, resolver: PermissionResolver, clientId: Option[String])
    extends AccessPolicy {

  override def decide(rule: AccessRule, principal: Option[Principal], context: AccessContext): IO[AccessDecision] =
    if (rule.public) IO.pure(AccessDecision.Granted)
    else principal.fold(IO.pure(AccessDecision.Unauthenticated))(decided(rule, _, context))

  private def decided(rule: AccessRule, principal: Principal, context: AccessContext): IO[AccessDecision] = {
    val missingRoles = if (rule.roles.isEmpty || hasRole(rule.roles, principal)) Set.empty[Role] else rule.roles
    missingPermissions(rule, principal, context).map(missing => decision(missingRoles, missing))
  }

  private def decision(missingRoles: Set[Role], missingPermissions: Set[Permission]): AccessDecision =
    if (missingRoles.isEmpty && missingPermissions.isEmpty) AccessDecision.Granted
    else AccessDecision.Forbidden(missingRoles, missingPermissions)

  private def hasRole(required: Set[Role], principal: Principal): Boolean =
    index.effectiveRoles(index.rolesOf(principal, clientId)).exists(required.contains)

  private def missingPermissions(rule: AccessRule, principal: Principal, context: AccessContext): IO[Set[Permission]] =
    if (rule.permissions.isEmpty) IO.pure(Set.empty)
    else resolver.permissions(principal, context).map(rule.permissions.diff)
}
