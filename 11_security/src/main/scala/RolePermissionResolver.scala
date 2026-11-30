package dev.coilix.security

import cats.effect.IO

/**
 * The default [[dev.coilix.security.PermissionResolver]]: a principal has the permissions of its roles in the
 * [[dev.coilix.security.PermissionIndex]], whatever the request.
 *
 * @param index
 *   the roles of the application
 * @param clientId
 *   the client whose roles count, from `coilix.security.client-id`
 */
case class RolePermissionResolver(index: PermissionIndex, clientId: Option[String]) extends PermissionResolver {

  override def permissions(principal: Principal, context: AccessContext): IO[Set[Permission]] =
    IO.pure(index.permissionsOf(index.rolesOf(principal, clientId)))
}
