package dev.coilix.security

import scala.annotation.StaticAnnotation

/**
 * Lets only principals with at least one of the roles call an operation, or every operation of a type; on an operation it
 * replaces the roles of its type. The roles are objects, so a misspelt role does not compile:
 *
 * ```scala
 * @RolesAllowed(ShopRole.Manager)
 * def refund(order: OrderId): IO[Unit]
 * ```
 *
 * @param roles
 *   the roles, of which the principal needs one
 */
final class RolesAllowed(val roles: Role*) extends StaticAnnotation
