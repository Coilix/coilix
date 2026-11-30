package dev.coilix.security

import cats.effect.IO

/**
 * Decides which permissions a principal has for a request, for [[dev.coilix.security.Requires]].
 *
 * [[dev.coilix.security.RolePermissionResolver]] grants the permissions of the roles of the principal. An application with
 * permissions that depend on the request, such as the organization a user acts for, registers its own bean of this type:
 *
 * ```scala
 * @Component
 * final class OrganizationPermissions(assignments: Assignments) extends PermissionResolver {
 *   override def permissions(principal: Principal, context: AccessContext): IO[Set[Permission]] =
 *     assignments.of(principal.id, context.attribute("x-organization")).map(_.flatMap(_.permissions))
 * }
 * ```
 */
trait PermissionResolver {

  /** The permissions of the principal for the request. */
  def permissions(principal: Principal, context: AccessContext): IO[Set[Permission]]
}
