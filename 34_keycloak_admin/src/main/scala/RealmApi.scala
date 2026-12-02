package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.AdminEvent
import dev.coilix.keycloak.admin.model.ClientSessionStats
import dev.coilix.keycloak.admin.model.ClientTypes
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.ComponentType
import dev.coilix.keycloak.admin.model.Event
import dev.coilix.keycloak.admin.model.EventsConfig
import dev.coilix.keycloak.admin.model.Group
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.ImportPolicy
import dev.coilix.keycloak.admin.model.LogoutResult
import dev.coilix.keycloak.admin.model.NewClient
import dev.coilix.keycloak.admin.model.PartialImportResult
import dev.coilix.keycloak.admin.model.Realm
import dev.coilix.keycloak.admin.model.RealmChange
import dev.coilix.keycloak.admin.model.RealmKeys
import dev.coilix.keycloak.admin.model.RequiredActionAlias
import io.circe.Json
import io.circe.syntax.*

/**
 * The settings and services of one realm (`/admin/realms/{realm}`).
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the name of the realm
 */
case class RealmApi(client: KeycloakAdminClient, realm: String) {

  /** `/admin/realms/{realm}`. */
  def path: AdminPath = AdminPath.realm(realm)

  /** The users of the realm. */
  def users: UsersApi = UsersApi(client, path)

  /** The groups of the realm. */
  def groups: GroupsApi = GroupsApi(client, path)

  /** The clients of the realm. */
  def clients: ClientsApi = ClientsApi(client, path)

  /** The client scopes of the realm. */
  def clientScopes: ClientScopesApi = ClientScopesApi(client, path)

  /** The identity providers of the realm. */
  def identityProviders: IdentityProvidersApi = IdentityProvidersApi(client, path)

  /** The authentication flows, executions and authenticator settings of the realm. */
  def authentication: AuthenticationApi = AuthenticationApi(client, path)

  /** The required actions of the realm. */
  def requiredActions: RequiredActionsApi = RequiredActionsApi(client, path)

  /** The components of the realm, such as user federations and key providers. */
  def components: ComponentsApi = ComponentsApi(client, path)

  /** The user federations of the realm and the tests of LDAP servers. */
  def userStorage: UserStorageApi = UserStorageApi(client, path)

  /** The user profile of the realm. */
  def userProfile: UserProfileApi = UserProfileApi(client, path)

  /** The organizations of the realm, which needs `organizationsEnabled`. */
  def organizations: OrganizationsApi = OrganizationsApi(client, path)

  /** Brute force detection of the realm. */
  def attackDetection: AttackDetectionApi = AttackDetectionApi(client, path)

  /** The realm roles. */
  def roles: RolesApi = RolesApi(client, path / "roles")

  /** The roles of the client with the internal id `clientUuid`. */
  def clientRoles(clientUuid: ClientUuid): RolesApi =
    RolesApi(client, path / "clients" / ("client-uuid" -> clientUuid.value) / "roles")

  /** The realm and client roles by their ids. */
  def rolesById: RolesByIdApi = RolesByIdApi(client, path / "roles-by-id")

  /** The settings of the realm. */
  def get: EitherIO[KeycloakError, Realm] = client.send(AdminRequest.read[Realm](AdminMethod.Get, path))

  /** Changes the settings of the realm. */
  def update(change: RealmChange): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, path).withJson(change))

  /** Deletes the realm with everything in it. */
  def delete: EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, path))

  /** The user events that match `query`, one page, newest first unless the query says otherwise. */
  def events(query: EventQuery = EventQuery(), page: Page = Page()): EitherIO[KeycloakError, List[Event]] =
    client.send(AdminRequest.read[List[Event]](AdminMethod.Get, path / "events").withQuery(query.parameters*).paged(page))

  /** Deletes all user events. */
  def clearEvents: EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, path / "events"))

  /** The admin events that match `query`, one page. */
  def adminEvents(query: AdminEventQuery = AdminEventQuery(), page: Page = Page()): EitherIO[KeycloakError, List[AdminEvent]] =
    client.send(AdminRequest.read[List[AdminEvent]](
      AdminMethod.Get,
      path / "admin-events"
    ).withQuery(query.parameters*).paged(page))

  /** Deletes all admin events. */
  def clearAdminEvents: EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, path / "admin-events"))

  /** What events the realm records. */
  def eventsConfig: EitherIO[KeycloakError, EventsConfig] =
    client.send(AdminRequest.read[EventsConfig](AdminMethod.Get, path / "events" / "config"))

  /** Sets what events the realm records. */
  def updateEventsConfig(config: EventsConfig): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, path / "events" / "config").withJson(config))

  /** The groups every new user joins. */
  def defaultGroups: EitherIO[KeycloakError, List[Group]] =
    client.send(AdminRequest.read[List[Group]](AdminMethod.Get, path / "default-groups"))

  /** Makes every new user join the group `id`. */
  def addDefaultGroup(id: GroupId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, path / "default-groups" / ("groupId" -> id.value)))

  /** Stops new users from joining the group `id`. */
  def removeDefaultGroup(id: GroupId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, path / "default-groups" / ("groupId" -> id.value)))

  /** The keys of the realm and the active key of each algorithm. */
  def keys: EitherIO[KeycloakError, RealmKeys] = client.send(AdminRequest.read[RealmKeys](AdminMethod.Get, path / "keys"))

  /**
   * Sends a test e-mail with the SMTP settings `settings`, such as `host`, `port`, `from` and `auth`, to the e-mail of the
   * signed-in user; `ServerFailure` with the reason of Keycloak when it cannot be sent.
   */
  def testSmtp(settings: Map[String, String]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, path / "testSMTPConnection").withJson(settings))

  /** Ends all sessions of the realm and tells its clients. */
  def logoutAll: EitherIO[KeycloakError, LogoutResult] =
    client.send(AdminRequest.read[LogoutResult](AdminMethod.Post, path / "logout-all"))

  /** Ends the session `session`, or the offline session with that id when `offline`. */
  def deleteSession(session: String, offline: Boolean = false): EitherIO[KeycloakError, Unit] =
    client.send(
      AdminRequest.run(AdminMethod.Delete, path / "sessions" / ("session" -> session)).withQuery("isOffline" ->
        Some(offline.toString))
    )

  /** Pushes the not-before time of the realm to its clients with an admin URL, so they reject older tokens. */
  def pushRevocation: EitherIO[KeycloakError, LogoutResult] =
    client.send(AdminRequest.read[LogoutResult](AdminMethod.Post, path / "push-revocation"))

  /** The number of active and offline sessions of each client that has any. */
  def clientSessionStats: EitherIO[KeycloakError, List[ClientSessionStats]] =
    client.send(AdminRequest.read[List[ClientSessionStats]](AdminMethod.Get, path / "client-session-stats"))

  /** The required actions that register a credential, such as `ConfigureTotp`. */
  def credentialRegistrators: EitherIO[KeycloakError, List[RequiredActionAlias]] =
    client.send(AdminRequest.read[List[RequiredActionAlias]](AdminMethod.Get, path / "credential-registrators"))

  /** The kinds of client registration policies, with their settings. */
  def clientRegistrationPolicyProviders: EitherIO[KeycloakError, List[ComponentType]] =
    client.send(AdminRequest.read[List[ComponentType]](AdminMethod.Get, path / "client-registration-policy" / "providers"))

  /** Turns a client descriptor, such as SAML metadata or an OpenID Connect registration document, into a client to create. */
  def convertClientDescription(description: String): EitherIO[KeycloakError, NewClient] =
    client.send(AdminRequest.read[NewClient](AdminMethod.Post, path / "client-description-converter").withText(description))

  /** The client types of the realm and of the server; needs the `client-types` feature. */
  def clientTypes: EitherIO[KeycloakError, ClientTypes] =
    client.send(AdminRequest.read[ClientTypes](AdminMethod.Get, path / "client-types"))

  /** Replaces the client types of the realm with those of `changed`; needs the `client-types` feature. */
  def updateClientTypes(changed: ClientTypes): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, path / "client-types").withJson(changed.copy(globalClientTypes = Nil)))

  /**
   * The realm as JSON with its groups and roles and its clients when asked for, secrets masked, as
   * [[dev.coilix.keycloak.admin.RealmApi.partialImport]] takes it.
   */
  def partialExport(clients: Boolean = false, groupsAndRoles: Boolean = false): EitherIO[KeycloakError, Json] =
    client.send(
      AdminRequest
        .read[Json](AdminMethod.Post, path / "partial-export")
        .withQuery("exportClients" -> Some(clients.toString), "exportGroupsAndRoles" -> Some(groupsAndRoles.toString))
    )

  /**
   * Imports the users, groups, roles, clients and identity providers of `content`, a realm export, deciding by `policy` for
   * those that exist; `Conflict` when `policy` is `Fail` and one exists. Groups need their `path`.
   */
  def partialImport(content: Json, policy: ImportPolicy): EitherIO[KeycloakError, PartialImportResult] =
    client.send(
      AdminRequest
        .read[PartialImportResult](AdminMethod.Post, path / "partialImport")
        .withJson(content.mapObject(_.add("ifResourceExists", policy.asJson)))
    )

  /** The texts of the realm that override the messages of its themes. */
  def localization: LocalizationApi = LocalizationApi(client, path)

  /** The workflows of the realm; they need the preview feature `workflows`. */
  def workflows: WorkflowsApi = WorkflowsApi(client, path)

  /** The client policies and client profiles of the realm. */
  def clientPolicies: ClientPoliciesApi = ClientPoliciesApi(client, path)
}
