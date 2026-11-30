package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.security.AccessContext
import dev.coilix.security.AccessDecision
import dev.coilix.security.AccessPolicy
import dev.coilix.security.AccessRule
import dev.coilix.security.AccessRules
import dev.coilix.security.Principal

/**
 * Decides whether a member of the staff may call an operation of the [[dev.coilix.demo.workshop.ServiceBoardApi]], from the
 * access annotations of the trait, as the `web` module will do for endpoints.
 *
 * @param policy
 *   the access policy of the application
 * @param rules
 *   the rules of the operations, read from the annotations at compile time
 */
case class ServiceBoardGate(policy: AccessPolicy, rules: Map[String, AccessRule]) {

  /** The decision for the principal, if there is one, calling the operation. */
  def check(operation: String, principal: Option[Principal]): IO[AccessDecision] =
    policy.decide(rules.getOrElse(operation, AccessRule.authenticated), principal, AccessContext())
}

/** Creating the gate. */
object ServiceBoardGate {

  /** The gate with the rules of [[dev.coilix.demo.workshop.ServiceBoardApi]]. */
  def apply(policy: AccessPolicy): ServiceBoardGate = ServiceBoardGate(policy, AccessRules.of[ServiceBoardApi])
}
