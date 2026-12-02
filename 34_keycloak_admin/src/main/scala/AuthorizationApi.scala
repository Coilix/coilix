package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ResourceServer

/**
 * The authorization services of a client (`/admin/realms/{realm}/clients/{client-uuid}/authz/resource-server`): its settings
 * as a resource server, its resources, scopes, policies and permissions. The client needs `authorizationServicesEnabled`:
 *
 * ```scala
 * val authorization = realm.clients.authorization(orders)
 * for {
 *   _ <- authorization.scopes.create(AuthorizationScope(name = "view"))
 *   _ <- authorization.resources.create(AuthorizationResource(name = "invoice", scopes = List(AuthorizationScope(name = "view"))))
 *   _ <- authorization.policies.create(Policy("clerks", PolicyRule.Role(List(PolicyRole("clerk")))))
 *   _ <- authorization.permissions.create(
 *          Policy("view invoices", PolicyRule.ScopePermission(List("invoice"), List("view"), policies = List("clerks")))
 *        )
 * } yield ()
 * ```
 *
 * @param client
 *   sends the calls
 * @param server
 *   the path of the resource server of the client
 */
case class AuthorizationApi(client: KeycloakAdminClient, server: AdminPath) {

  /** The settings of the resource server, without its resources and policies. */
  def settings: EitherIO[KeycloakError, ResourceServer] = client.send(AdminRequest.read[ResourceServer](AdminMethod.Get, server))

  /** Changes the enforcement mode, the decision strategy and remote resource management to those of `changed`. */
  def update(changed: ResourceServer): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, server).withJson(changed))

  /** The settings with all resources, scopes and policies, referring to each other by name, as an import takes them. */
  def exportSettings: EitherIO[KeycloakError, ResourceServer] =
    client.send(AdminRequest.read[ResourceServer](AdminMethod.Get, server / "settings"))

  /** Adds the resources, scopes and policies of an export to this resource server and takes over its settings. */
  def importSettings(exported: ResourceServer): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, server / "import").withJson(exported))

  /** The resources the server protects. */
  def resources: AuthorizationResourcesApi = AuthorizationResourcesApi(client, server)

  /** The scopes of its resources. */
  def scopes: AuthorizationScopesApi = AuthorizationScopesApi(client, server)

  /** The policies, which decide who is granted. */
  def policies: PoliciesApi = PoliciesApi(client, server, "policy")

  /** The permissions, which give resources and scopes to whom their policies grant. */
  def permissions: PoliciesApi = PoliciesApi(client, server, "permission")
}
