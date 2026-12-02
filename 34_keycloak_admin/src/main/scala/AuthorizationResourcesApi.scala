package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.AuthorizationResource
import dev.coilix.keycloak.admin.model.AuthorizationScope
import dev.coilix.keycloak.admin.model.PolicySummary

/**
 * The resources of a resource server (`.../authz/resource-server/resource`).
 *
 * @param client
 *   sends the calls
 * @param server
 *   the path of the resource server
 */
case class AuthorizationResourcesApi(client: KeycloakAdminClient, server: AdminPath) {

  private val resources: AdminPath = server / "resource"

  /** The resources that match `query`. */
  def list(query: ResourceQuery = ResourceQuery(), page: Page = Page()): EitherIO[KeycloakError, List[AuthorizationResource]] =
    client.send(
      AdminRequest.read[List[AuthorizationResource]](AdminMethod.Get, resources).withQuery(query.parameters*).paged(page)
    )

  /** Creates `resource` with the scopes it names and returns it with its id. */
  def create(resource: AuthorizationResource): EitherIO[KeycloakError, AuthorizationResource] =
    client.send(AdminRequest.read[AuthorizationResource](AdminMethod.Post, resources).withJson(resource.copy(id = None)))

  /** The resource `id`. */
  def get(id: String): EitherIO[KeycloakError, AuthorizationResource] =
    client.send(AdminRequest.read[AuthorizationResource](AdminMethod.Get, resource(id)))

  /** The resource named `name`, if any. */
  def find(name: String): EitherIO[KeycloakError, Option[AuthorizationResource]] =
    client.send(
      AdminRequest.read[Option[AuthorizationResource]](AdminMethod.Get, resources / "search").withQuery("name" -> Some(name))
    )

  /** Replaces the resource `id` with `changed`, usually one read and copied. */
  def update(id: String, changed: AuthorizationResource): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, resource(id)).withJson(changed.copy(id = Some(id))))

  /** Deletes the resource `id`. */
  def delete(id: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, resource(id)))

  /** The attributes of the resource `id`. */
  def attributes(id: String): EitherIO[KeycloakError, Map[String, List[String]]] =
    client.send(AdminRequest.read[Map[String, List[String]]](AdminMethod.Get, resource(id) / "attributes"))

  /** The scope-based permissions that name the resource `id`. */
  def permissions(id: String): EitherIO[KeycloakError, List[PolicySummary]] =
    client.send(AdminRequest.read[List[PolicySummary]](AdminMethod.Get, resource(id) / "permissions"))

  /** The scopes of the resource `id`. */
  def scopes(id: String): EitherIO[KeycloakError, List[AuthorizationScope]] =
    client.send(AdminRequest.read[List[AuthorizationScope]](AdminMethod.Get, resource(id) / "scopes"))

  private def resource(id: String): AdminPath = resources / ("resource-id" -> id)
}
