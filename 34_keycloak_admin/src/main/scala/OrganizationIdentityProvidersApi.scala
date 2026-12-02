package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.Group
import dev.coilix.keycloak.admin.model.IdentityProvider
import dev.coilix.keycloak.admin.model.OrganizationLink
import io.circe.Json

/**
 * The identity providers of the realm linked to an organization (`.../organizations/{org-id}/identity-providers`), by alias.
 *
 * @param client
 *   sends the calls
 * @param organization
 *   the path of the organization
 */
case class OrganizationIdentityProvidersApi(client: KeycloakAdminClient, organization: AdminPath) {

  private val providers: AdminPath = organization / "identity-providers"

  /** The linked providers, with their links in `organizationLinks`. */
  def list: EitherIO[KeycloakError, List[IdentityProvider]] =
    client.send(AdminRequest.read[List[IdentityProvider]](AdminMethod.Get, providers))

  /** Links the provider `alias` of the realm; `Conflict` when another organization has it. */
  def add(alias: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, providers).withJson(Json.fromString(alias)))

  /** The linked provider `alias`. */
  def get(alias: String): EitherIO[KeycloakError, IdentityProvider] =
    client.send(AdminRequest.read[IdentityProvider](AdminMethod.Get, provider(alias)))

  /** Changes whether users of the provider `alias` join the organization, and how. */
  def update(alias: String, link: OrganizationLink): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, provider(alias)).withJson(link))

  /** Unlinks the provider `alias`, which stays in the realm. */
  def remove(alias: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, provider(alias)))

  /** The groups of the organization that users of the provider `alias` join, one page. */
  def groups(alias: String, query: GroupQuery = GroupQuery(), page: Page = Page()): EitherIO[KeycloakError, List[Group]] =
    client.send(AdminRequest.read[List[Group]](
      AdminMethod.Get,
      provider(alias) / "groups"
    ).withQuery(query.parameters*).paged(page))

  private def provider(alias: String): AdminPath = providers / ("alias" -> alias)
}
