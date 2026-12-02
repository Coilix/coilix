package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.AuthorizationResource
import dev.coilix.keycloak.admin.model.AuthorizationScope
import dev.coilix.keycloak.admin.model.PolicySummary

/**
 * The scopes of a resource server (`.../authz/resource-server/scope`).
 *
 * @param client
 *   sends the calls
 * @param server
 *   the path of the resource server
 */
case class AuthorizationScopesApi(client: KeycloakAdminClient, server: AdminPath) {

  private val scopes: AdminPath = server / "scope"

  /** The scopes whose name contains `name`, or all. */
  def list(name: Option[String] = None, page: Page = Page()): EitherIO[KeycloakError, List[AuthorizationScope]] =
    client.send(AdminRequest.read[List[AuthorizationScope]](AdminMethod.Get, scopes).withQuery("name" -> name).paged(page))

  /** Creates `scope` and returns it with its id. */
  def create(scope: AuthorizationScope): EitherIO[KeycloakError, AuthorizationScope] =
    client.send(AdminRequest.read[AuthorizationScope](AdminMethod.Post, scopes).withJson(scope.copy(id = None)))

  /** The scope `id`. */
  def get(id: String): EitherIO[KeycloakError, AuthorizationScope] =
    client.send(AdminRequest.read[AuthorizationScope](AdminMethod.Get, scope(id)))

  /** The scope named `name`, if any. */
  def find(name: String): EitherIO[KeycloakError, Option[AuthorizationScope]] =
    client.send(
      AdminRequest.read[Option[AuthorizationScope]](AdminMethod.Get, scopes / "search").withQuery("name" -> Some(name))
    )

  /** Replaces the scope `id` with `changed`. */
  def update(id: String, changed: AuthorizationScope): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, scope(id)).withJson(changed.copy(id = Some(id))))

  /** Deletes the scope `id`. */
  def delete(id: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, scope(id)))

  /** The resources that have the scope `id`. */
  def resources(id: String): EitherIO[KeycloakError, List[AuthorizationResource]] =
    client.send(AdminRequest.read[List[AuthorizationResource]](AdminMethod.Get, scope(id) / "resources"))

  /** The permissions that name the scope `id`. */
  def permissions(id: String): EitherIO[KeycloakError, List[PolicySummary]] =
    client.send(AdminRequest.read[List[PolicySummary]](AdminMethod.Get, scope(id) / "permissions"))

  private def scope(id: String): AdminPath = scopes / ("scope-id" -> id)
}
