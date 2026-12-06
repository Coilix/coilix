package dev.coilix.security

import cats.effect.IO

/**
 * Decides whether a request may call an operation, for the modules that enforce [[dev.coilix.security.AccessRule]], such as
 * HTTP endpoints. One bean decides for every type of user; a policy of the application that treats some type in its own way
 * matches on it and leaves the rest to [[dev.coilix.security.DefaultAccessPolicy]]:
 *
 * ```scala
 * @Component
 * final class ShopPolicy(index: PermissionIndex, resolver: Option[PermissionResolver]) extends AccessPolicy {
 *   private val default = DefaultAccessPolicy(index, resolver)
 *
 *   override def decide(rule: AccessRule, user: Option[SecuredUser], context: AccessContext): IO[AccessDecision] =
 *     user match {
 *       case Some(shopper: ShopUser) if shopper.account.blocked => IO.pure(AccessDecision.Forbidden(rule.roles, rule.permissions))
 *       case _                                                  => default.decide(rule, user, context)
 *     }
 * }
 * ```
 */
trait AccessPolicy {

  /**
   * The decision for a request with the user, if it has one, calling an operation with the rule.
   *
   * A public operation is granted. Otherwise a request without a user is unauthenticated, and a user needs one of the roles
   * and all permissions of the rule.
   */
  def decide(rule: AccessRule, user: Option[SecuredUser], context: AccessContext): IO[AccessDecision]
}
