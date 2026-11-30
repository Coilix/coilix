package dev.coilix.security

import cats.effect.IO

/**
 * Decides whether a request may call an operation, for the modules that enforce [[dev.coilix.security.AccessRule]], such as
 * HTTP endpoints.
 */
trait AccessPolicy {

  /**
   * The decision for a request with the principal, if it has one, calling an operation with the rule.
   *
   * A public operation is granted. Otherwise a request without a principal is unauthenticated, and a principal needs one of
   * the roles and all permissions of the rule.
   */
  def decide(rule: AccessRule, principal: Option[Principal], context: AccessContext): IO[AccessDecision]
}
