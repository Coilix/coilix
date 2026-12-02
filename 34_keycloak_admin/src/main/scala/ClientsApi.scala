package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.Client
import dev.coilix.keycloak.admin.model.ClientCertificate
import dev.coilix.keycloak.admin.model.ClientChange
import dev.coilix.keycloak.admin.model.ClientScope
import dev.coilix.keycloak.admin.model.ClientScopeId
import dev.coilix.keycloak.admin.model.ClientSecret
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.InitialAccessToken
import dev.coilix.keycloak.admin.model.KeyStoreSettings
import dev.coilix.keycloak.admin.model.KeyUpload
import dev.coilix.keycloak.admin.model.LogoutResult
import dev.coilix.keycloak.admin.model.ManagementPermissions
import dev.coilix.keycloak.admin.model.MapperEvaluation
import dev.coilix.keycloak.admin.model.NewClient
import dev.coilix.keycloak.admin.model.NewInitialAccessToken
import dev.coilix.keycloak.admin.model.Role
import dev.coilix.keycloak.admin.model.User
import dev.coilix.keycloak.admin.model.UserSession
import io.circe.Json
import scodec.bits.ByteVector

/**
 * The clients of a realm (`/admin/realms/{realm}/clients`). Clients are addressed by their internal id; `find` gives it for a
 * `clientId`:
 *
 * ```scala
 * shop.clients.find("orders").flatMap(_.traverse(orders => shop.clientRoles(orders.id).list()))
 * ```
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class ClientsApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val clients: AdminPath = realm / "clients"

  /** The clients that match `query`, one page. */
  def list(query: ClientQuery = ClientQuery(), page: Page = Page()): EitherIO[KeycloakError, List[Client]] =
    client.send(AdminRequest.read[List[Client]](AdminMethod.Get, clients).withQuery(query.parameters*).paged(page))

  /** The client with exactly the `clientId` `clientId`, if there is one. */
  def find(clientId: String): EitherIO[KeycloakError, Option[Client]] =
    list(ClientQuery(clientId = Some(clientId))).map(_.find(_.clientId == clientId))

  /** Creates `created` and returns its internal id; `Conflict` when the `clientId` is taken. */
  def create(created: NewClient): EitherIO[KeycloakError, ClientUuid] =
    client.send(AdminRequest.create(clients, ClientUuid(_)).withJson(created))

  /** The client `id`. */
  def get(id: ClientUuid): EitherIO[KeycloakError, Client] = client.send(AdminRequest.read[Client](AdminMethod.Get, path(id)))

  /** Changes the client `id`. */
  def update(id: ClientUuid, change: ClientChange): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, path(id)).withJson(change))

  /** Deletes the client `id` with its roles. */
  def delete(id: ClientUuid): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, path(id)))

  /** The secret of the confidential client `id`. */
  def secret(id: ClientUuid): EitherIO[KeycloakError, ClientSecret] =
    client.send(AdminRequest.read[ClientSecret](AdminMethod.Get, path(id) / "client-secret"))

  /** Generates a new secret for the client `id` and returns it; with secret rotation the old one stays valid for a while. */
  def regenerateSecret(id: ClientUuid): EitherIO[KeycloakError, ClientSecret] =
    client.send(AdminRequest.read[ClientSecret](AdminMethod.Post, path(id) / "client-secret"))

  /** The previous secret of the client `id` that rotation keeps valid, if any. */
  def rotatedSecret(id: ClientUuid): EitherIO[KeycloakError, Option[ClientSecret]] =
    client.send(AdminRequest.read[Option[ClientSecret]](AdminMethod.Get, path(id) / "client-secret" / "rotated"))

  /** Ends the validity of the previous secret of the client `id`. */
  def invalidateRotatedSecret(id: ClientUuid): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, path(id) / "client-secret" / "rotated"))

  /** The key or certificate of the client `id` stored under `attribute`, such as `jwt.credential`. */
  def certificate(id: ClientUuid, attribute: String): EitherIO[KeycloakError, ClientCertificate] =
    client.send(AdminRequest.read[ClientCertificate](AdminMethod.Get, certificatePath(id, attribute)))

  /** Generates a new key pair for the client `id` under `attribute` and returns it with its private key. */
  def generateCertificate(id: ClientUuid, attribute: String): EitherIO[KeycloakError, ClientCertificate] =
    client.send(AdminRequest.read[ClientCertificate](AdminMethod.Post, certificatePath(id, attribute) / "generate"))

  /** The key of the client `id` under `attribute` packed into a key store as `settings` describe. */
  def downloadKeyStore(id: ClientUuid, attribute: String, settings: KeyStoreSettings): EitherIO[KeycloakError, ByteVector] =
    client.send(AdminRequest.bytes(AdminMethod.Post, certificatePath(id, attribute) / "download").withJson(settings))

  /** Generates a new key pair for the client `id` under `attribute` and returns it packed into a key store. */
  def generateKeyStore(id: ClientUuid, attribute: String, settings: KeyStoreSettings): EitherIO[KeycloakError, ByteVector] =
    client.send(AdminRequest.bytes(AdminMethod.Post, certificatePath(id, attribute) / "generate-and-download").withJson(settings))

  /** Stores the key pair or certificate of `upload` for the client `id` under `attribute`, with a private key when it has one. */
  def uploadKey(id: ClientUuid, attribute: String, upload: KeyUpload): EitherIO[KeycloakError, ClientCertificate] =
    client.send(AdminRequest.read[ClientCertificate](AdminMethod.Post, certificatePath(id, attribute) / "upload").withMultipart(
      List(AdminFile("file", "upload", upload.content)),
      upload.fields*
    ))

  /** Stores only the certificate or public key of `upload` for the client `id` under `attribute`. */
  def uploadCertificate(id: ClientUuid, attribute: String, upload: KeyUpload): EitherIO[KeycloakError, ClientCertificate] =
    client.send(
      AdminRequest
        .read[ClientCertificate](AdminMethod.Post, certificatePath(id, attribute) / "upload-certificate")
        .withMultipart(List(AdminFile("file", "upload", upload.content)), upload.fields*)
    )

  /** The client scopes always in the tokens of the client `id`. */
  def defaultScopes(id: ClientUuid): EitherIO[KeycloakError, List[ClientScope]] =
    client.send(AdminRequest.read[List[ClientScope]](AdminMethod.Get, path(id) / "default-client-scopes"))

  /** Adds `scope` to the default client scopes of the client `id`. */
  def addDefaultScope(id: ClientUuid, scope: ClientScopeId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, scopePath(id, "default-client-scopes", scope)))

  /** Removes `scope` from the default client scopes of the client `id`. */
  def removeDefaultScope(id: ClientUuid, scope: ClientScopeId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, scopePath(id, "default-client-scopes", scope)))

  /** The client scopes the client `id` adds to tokens when a request asks for them. */
  def optionalScopes(id: ClientUuid): EitherIO[KeycloakError, List[ClientScope]] =
    client.send(AdminRequest.read[List[ClientScope]](AdminMethod.Get, path(id) / "optional-client-scopes"))

  /** Adds `scope` to the optional client scopes of the client `id`. */
  def addOptionalScope(id: ClientUuid, scope: ClientScopeId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, scopePath(id, "optional-client-scopes", scope)))

  /** Removes `scope` from the optional client scopes of the client `id`. */
  def removeOptionalScope(id: ClientUuid, scope: ClientScopeId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, scopePath(id, "optional-client-scopes", scope)))

  /** The user of the service account of the client `id`, to grant it roles. */
  def serviceAccount(id: ClientUuid): EitherIO[KeycloakError, User] =
    client.send(AdminRequest.read[User](AdminMethod.Get, path(id) / "service-account-user"))

  /** The sessions of the client `id`, one page. */
  def sessions(id: ClientUuid, page: Page = Page()): EitherIO[KeycloakError, List[UserSession]] =
    client.send(AdminRequest.read[List[UserSession]](AdminMethod.Get, path(id) / "user-sessions").paged(page))

  /** The offline sessions of the client `id`, one page. */
  def offlineSessions(id: ClientUuid, page: Page = Page()): EitherIO[KeycloakError, List[UserSession]] =
    client.send(AdminRequest.read[List[UserSession]](AdminMethod.Get, path(id) / "offline-sessions").paged(page))

  /** How many sessions the client `id` has. */
  def sessionCount(id: ClientUuid): EitherIO[KeycloakError, Long] = countOf(path(id) / "session-count")

  /** How many offline sessions the client `id` has. */
  def offlineSessionCount(id: ClientUuid): EitherIO[KeycloakError, Long] = countOf(path(id) / "offline-session-count")

  /** Tells the registered nodes of the client `id` to drop tokens issued before now. */
  def pushRevocation(id: ClientUuid): EitherIO[KeycloakError, LogoutResult] =
    client.send(AdminRequest.read[LogoutResult](AdminMethod.Post, path(id) / "push-revocation"))

  /** The protocol mappers of the client `id`. */
  def mappers(id: ClientUuid): ProtocolMappersApi = ProtocolMappersApi(client, path(id))

  /** The authorization services of the client `id`, which needs `authorizationServicesEnabled`. */
  def authorization(id: ClientUuid): AuthorizationApi = AuthorizationApi(client, path(id) / "authz" / "resource-server")

  /** The roles the client `id` may put into tokens, when it does not allow the full scope. */
  def scopeMappings(id: ClientUuid): RoleMappingsApi = RoleMappingsApi.scopes(client, path(id))

  /** The protocol mappers that apply to the tokens of the client `id` with the scopes `scope`, such as `openid email`. */
  def evaluateMappers(id: ClientUuid, scope: String = "openid"): EitherIO[KeycloakError, List[MapperEvaluation]] =
    client.send(AdminRequest.read[List[MapperEvaluation]](AdminMethod.Get, evaluation(id) / "protocol-mappers").withQuery("scope" ->
      Some(scope)))

  /** The claims of an access token the client `id` would get for the user `userId` with the scopes `scope`. */
  def exampleAccessToken(
    id:       ClientUuid,
    userId:   String,
    scope:    String         = "openid",
    audience: Option[String] = None
  ): EitherIO[KeycloakError, Json] =
    client.send(
      AdminRequest
        .read[Json](AdminMethod.Get, evaluation(id) / "generate-example-access-token")
        .withQuery("userId" -> Some(userId), "scope" -> Some(scope), "audience" -> audience)
    )

  /** The claims of an ID token the client `id` would get for the user `userId` with the scopes `scope`. */
  def exampleIdToken(
    id:       ClientUuid,
    userId:   String,
    scope:    String         = "openid",
    audience: Option[String] = None
  ): EitherIO[KeycloakError, Json] =
    client.send(
      AdminRequest
        .read[Json](AdminMethod.Get, evaluation(id) / "generate-example-id-token")
        .withQuery("userId" -> Some(userId), "scope" -> Some(scope), "audience" -> audience)
    )

  /** The claims the userinfo endpoint would return to the client `id` for the user `userId` with the scopes `scope`. */
  def exampleUserInfo(id: ClientUuid, userId: String, scope: String = "openid"): EitherIO[KeycloakError, Json] =
    client.send(
      AdminRequest
        .read[Json](AdminMethod.Get, evaluation(id) / "generate-example-userinfo")
        .withQuery("userId" -> Some(userId), "scope" -> Some(scope))
    )

  /** The SAML response, as XML, the SAML client `id` would get for the user `userId`. */
  def exampleSamlResponse(
    id:       ClientUuid,
    userId:   String,
    scope:    String         = "openid",
    audience: Option[String] = None
  ): EitherIO[KeycloakError, String] =
    client.send(
      AdminRequest
        .read[String](AdminMethod.Get, evaluation(id) / "generate-example-saml-response")
        .withQuery("userId" -> Some(userId), "scope" -> Some(scope), "audience" -> audience)
    )

  /**
   * The roles of `container`, the name of the realm or the id of a client, that the scope of the client `id` lets into its
   * tokens.
   */
  def grantedRoles(id: ClientUuid, container: String): EitherIO[KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, roleScope(id, container) / "granted"))

  /** The roles of `container` that the scope of the client `id` keeps out of its tokens. */
  def notGrantedRoles(id: ClientUuid, container: String): EitherIO[KeycloakError, List[Role]] =
    client.send(AdminRequest.read[List[Role]](AdminMethod.Get, roleScope(id, container) / "not-granted"))

  /** The adapter configuration of the client `id` in the format of `provider`, such as `keycloak-oidc-keycloak-json`. */
  def installation(id: ClientUuid, provider: String): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.text(AdminMethod.Get, path(id) / "installation" / "providers" / ("providerId" -> provider)))

  /** Registers `node`, the host of an application node, with the client `id`, so Keycloak sends it logouts and revocations. */
  def registerNode(id: ClientUuid, node: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, path(id) / "nodes").withJson(Map("node" -> node)))

  /** Removes `node` from the registered nodes of the client `id`. */
  def unregisterNode(id: ClientUuid, node: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, path(id) / "nodes" / ("node" -> node)))

  /** Asks each registered node of the client `id` whether it answers. */
  def testNodes(id: ClientUuid): EitherIO[KeycloakError, LogoutResult] =
    client.send(AdminRequest.read[LogoutResult](AdminMethod.Get, path(id) / "test-nodes-available"))

  /** Issues a new registration access token for the client `id` and returns the client with it. */
  def regenerateRegistrationToken(id: ClientUuid): EitherIO[KeycloakError, Client] =
    client.send(AdminRequest.read[Client](AdminMethod.Post, path(id) / "registration-access-token"))

  /** Whether fine-grained admin permissions manage the client `id`. */
  def managementPermissions(id: ClientUuid): EitherIO[KeycloakError, ManagementPermissions] =
    client.send(AdminRequest.read[ManagementPermissions](AdminMethod.Get, path(id) / "management" / "permissions"))

  /** Turns fine-grained admin permissions of the client `id` on or off and returns them. */
  def manage(id: ClientUuid, enabled: Boolean): EitherIO[KeycloakError, ManagementPermissions] =
    client.send(
      AdminRequest.read[ManagementPermissions](
        AdminMethod.Put,
        path(id) / "management" / "permissions"
      ).withJson(ManagementPermissions(enabled))
    )

  /** The tokens that let clients register themselves. */
  def initialAccessTokens: EitherIO[KeycloakError, List[InitialAccessToken]] =
    client.send(AdminRequest.read[List[InitialAccessToken]](AdminMethod.Get, realm / "clients-initial-access"))

  /** Creates a token for client registration and returns it with its secret. */
  def createInitialAccessToken(token: NewInitialAccessToken): EitherIO[KeycloakError, InitialAccessToken] =
    client.send(AdminRequest.read[InitialAccessToken](AdminMethod.Post, realm / "clients-initial-access").withJson(token))

  /** Deletes the token for client registration `id`. */
  def deleteInitialAccessToken(id: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, realm / "clients-initial-access" / ("id" -> id)))

  private def path(id: ClientUuid): AdminPath = clients / ("client-uuid" -> id.value)

  private def certificatePath(id: ClientUuid, attribute: String): AdminPath = path(id) / "certificates" / ("attr" -> attribute)

  private def scopePath(id: ClientUuid, kind: String, scope: ClientScopeId): AdminPath = path(id) / kind /
    ("clientScopeId" -> scope.value)

  private def evaluation(id: ClientUuid): AdminPath = path(id) / "evaluate-scopes"

  private def roleScope(id: ClientUuid, container: String): AdminPath =
    evaluation(id) / "scope-mappings" / ("roleContainerId" -> container)

  private def countOf(path: AdminPath): EitherIO[KeycloakError, Long] =
    client.send(AdminRequest.read[Map[String, Long]](AdminMethod.Get, path)).map(_.getOrElse("count", 0L))
}
