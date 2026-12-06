package dev.coilix.security

/**
 * The [[dev.coilix.security.SecuredUser]] of a principal, for operations that take no user of the application: the roles of
 * the application whose names the principal has, made by [[dev.coilix.security.PermissionIndex.userOf]].
 *
 * @param principal
 *   who makes the request
 * @param roles
 *   the roles of the application the principal has
 */
case class PrincipalUser(principal: Principal, roles: Set[Role]) extends SecuredUser
