package dev.coilix.security

import scala.annotation.StaticAnnotation

/**
 * Lets only principals with all of the permissions call an operation, or every operation of a type; on an operation it
 * replaces the permissions of its type. The [[dev.coilix.security.PermissionResolver]] decides which permissions a principal
 * has:
 *
 * ```scala
 * @Requires(Orders.Refund)
 * def refund(order: OrderId): IO[Unit]
 * ```
 *
 * @param permissions
 *   the permissions, all of which the principal needs
 */
final class Requires(val permissions: Permission*) extends StaticAnnotation
