package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ClientScope
import dev.coilix.keycloak.admin.model.ClientScopeChange
import dev.coilix.keycloak.admin.model.ClientScopeId
import dev.coilix.keycloak.admin.model.NewClientScope

/**
 * The client scopes of a realm (`/admin/realms/{realm}/client-scopes`) and the scopes new clients get.
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class ClientScopesApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val scopes: AdminPath = realm / "client-scopes"

  /** All client scopes. */
  def list: EitherIO[KeycloakError, List[ClientScope]] = client.send(AdminRequest.read[List[ClientScope]](AdminMethod.Get, scopes))

  /** The client scope named `name`, if there is one. */
  def find(name: String): EitherIO[KeycloakError, Option[ClientScope]] = list.map(_.find(_.name == name))

  /** Creates `created` and returns its id; `Conflict` when the name is taken. */
  def create(created: NewClientScope): EitherIO[KeycloakError, ClientScopeId] =
    client.send(AdminRequest.create(scopes, ClientScopeId(_)).withJson(created))

  /** The client scope `id`. */
  def get(id: ClientScopeId): EitherIO[KeycloakError, ClientScope] =
    client.send(AdminRequest.read[ClientScope](AdminMethod.Get, path(id)))

  /** Changes the client scope `id`. */
  def update(id: ClientScopeId, change: ClientScopeChange): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, path(id)).withJson(change))

  /** Deletes the client scope `id`. */
  def delete(id: ClientScopeId): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, path(id)))

  /** The protocol mappers of the client scope `id`. */
  def mappers(id: ClientScopeId): ProtocolMappersApi = ProtocolMappersApi(client, path(id))

  /** The roles the client scope `id` lets clients put into tokens. */
  def scopeMappings(id: ClientScopeId): RoleMappingsApi = RoleMappingsApi.scopes(client, path(id))

  /** The client scopes every new client gets as default scopes. */
  def realmDefaults: EitherIO[KeycloakError, List[ClientScope]] =
    client.send(AdminRequest.read[List[ClientScope]](AdminMethod.Get, realm / "default-default-client-scopes"))

  /** Makes `id` a default scope of every new client. */
  def addRealmDefault(id: ClientScopeId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, realm / "default-default-client-scopes" / ("clientScopeId" -> id.value)))

  /** Stops giving `id` to new clients as a default scope. */
  def removeRealmDefault(id: ClientScopeId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, realm / "default-default-client-scopes" / ("clientScopeId" -> id.value)))

  /** The client scopes every new client gets as optional scopes. */
  def realmOptionals: EitherIO[KeycloakError, List[ClientScope]] =
    client.send(AdminRequest.read[List[ClientScope]](AdminMethod.Get, realm / "default-optional-client-scopes"))

  /** Makes `id` an optional scope of every new client. */
  def addRealmOptional(id: ClientScopeId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, realm / "default-optional-client-scopes" / ("clientScopeId" -> id.value)))

  /** Stops giving `id` to new clients as an optional scope. */
  def removeRealmOptional(id: ClientScopeId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, realm / "default-optional-client-scopes" / ("clientScopeId" -> id.value)))

  private def path(id: ClientScopeId): AdminPath = scopes / ("client-scope-id" -> id.value)
}
