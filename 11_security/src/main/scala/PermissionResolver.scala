package dev.coilix.security

import cats.effect.IO

/**
 * Gives a user permissions beyond those of its roles and its grants, for [[dev.coilix.security.Requires]], asked by
 * [[dev.coilix.security.DefaultAccessPolicy]] only for rules with permissions. It is optional: a user of the application
 * usually carries everything in its [[dev.coilix.security.SecuredUser.grants]], filled by its mapper. A resolver suits
 * permissions kept apart from the user, such as assignments in an organization:
 *
 * ```scala
 * @Component
 * final class OrganizationPermissions(assignments: Assignments) extends PermissionResolver {
 *   override def permissions(user: SecuredUser, context: AccessContext): IO[Set[Permission]] =
 *     user match {
 *       case shopper: ShopUser => assignments.of(shopper.account.id, context.attribute("x-organization"))
 *       case _                 => IO.pure(Set.empty)
 *     }
 * }
 * ```
 */
trait PermissionResolver {

  /** The extra permissions of the user for the request. */
  def permissions(user: SecuredUser, context: AccessContext): IO[Set[Permission]]
}
