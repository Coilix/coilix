package dev.coilix.keycloak.admin

import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.model.AdminResourceType
import dev.coilix.keycloak.admin.model.AuthenticationFlow
import dev.coilix.keycloak.admin.model.AuthenticationRequirement
import dev.coilix.keycloak.admin.model.AuthenticatorConfig
import dev.coilix.keycloak.admin.model.AuthorizationResource
import dev.coilix.keycloak.admin.model.AuthorizationScope
import dev.coilix.keycloak.admin.model.ClientChange
import dev.coilix.keycloak.admin.model.ClientPolicies
import dev.coilix.keycloak.admin.model.ClientPolicy
import dev.coilix.keycloak.admin.model.ClientPolicyExecutor
import dev.coilix.keycloak.admin.model.ClientProfile
import dev.coilix.keycloak.admin.model.ClientProfiles
import dev.coilix.keycloak.admin.model.ClientScopeChange
import dev.coilix.keycloak.admin.model.ClientScopeId
import dev.coilix.keycloak.admin.model.ClientType
import dev.coilix.keycloak.admin.model.ClientTypes
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.Component
import dev.coilix.keycloak.admin.model.CredentialType
import dev.coilix.keycloak.admin.model.DecisionStrategy
import dev.coilix.keycloak.admin.model.EvaluatedResource
import dev.coilix.keycloak.admin.model.EventType
import dev.coilix.keycloak.admin.model.EventsConfig
import dev.coilix.keycloak.admin.model.ExecutionInfo
import dev.coilix.keycloak.admin.model.FederatedIdentity
import dev.coilix.keycloak.admin.model.GroupChange
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.IdentityProvider
import dev.coilix.keycloak.admin.model.IdentityProviderMapper
import dev.coilix.keycloak.admin.model.ImportPolicy
import dev.coilix.keycloak.admin.model.InvitationStatus
import dev.coilix.keycloak.admin.model.KeyStoreFormat
import dev.coilix.keycloak.admin.model.KeyStoreSettings
import dev.coilix.keycloak.admin.model.LdapAuthType
import dev.coilix.keycloak.admin.model.LdapConnectionTest
import dev.coilix.keycloak.admin.model.LdapTestAction
import dev.coilix.keycloak.admin.model.MembershipType
import dev.coilix.keycloak.admin.model.NewGroup
import dev.coilix.keycloak.admin.model.NewInitialAccessToken
import dev.coilix.keycloak.admin.model.NewInvitation
import dev.coilix.keycloak.admin.model.NewOrganization
import dev.coilix.keycloak.admin.model.OperationType
import dev.coilix.keycloak.admin.model.Organization
import dev.coilix.keycloak.admin.model.OrganizationDomain
import dev.coilix.keycloak.admin.model.OrganizationId
import dev.coilix.keycloak.admin.model.OrganizationLink
import dev.coilix.keycloak.admin.model.Policy
import dev.coilix.keycloak.admin.model.PolicyEnforcementMode
import dev.coilix.keycloak.admin.model.PolicyEvaluation
import dev.coilix.keycloak.admin.model.PolicyRole
import dev.coilix.keycloak.admin.model.PolicyRule
import dev.coilix.keycloak.admin.model.PolicyType
import dev.coilix.keycloak.admin.model.Protocol
import dev.coilix.keycloak.admin.model.ProtocolMapper
import dev.coilix.keycloak.admin.model.RealmChange
import dev.coilix.keycloak.admin.model.RequiredAction
import dev.coilix.keycloak.admin.model.RequiredActionAlias
import dev.coilix.keycloak.admin.model.RequiredActionConfig
import dev.coilix.keycloak.admin.model.ResourceServer
import dev.coilix.keycloak.admin.model.Role
import dev.coilix.keycloak.admin.model.RoleChange
import dev.coilix.keycloak.admin.model.RoleId
import dev.coilix.keycloak.admin.model.TruststoreUse
import dev.coilix.keycloak.admin.model.UserId
import dev.coilix.keycloak.admin.model.UserProfileConfig
import dev.coilix.keycloak.admin.model.Workflow
import dev.coilix.keycloak.admin.model.WorkflowId
import io.circe.Json
import munit.CatsEffectSuite
import org.http4s.Status
import scala.concurrent.duration.DurationInt

/**
 * Checks that every operation of the services reaches the endpoint of the Admin API of Keycloak 26 with the method, path, query,
 * body and content type of its OpenAPI specification.
 */
final class AdminRoutesTest extends CatsEffectSuite {

  private final case class Route(
    name:     String,
    call: RealmApi => EitherIO[KeycloakError, ?],
    expected: (String, String, String, String, Option[String]),
    answer:   String = "[]"
  )

  private val user             = UserId("u1")
  private val c1               = ClientUuid("c1")
  private val clerk            = Role(RoleId("r1"), "clerk")
  private val role             = """{"id":"r1","name":"clerk"}"""
  private val json             = Some("application/json")
  private val scope            = ClientScopeId("s1")
  private val client           = """{"id":"c1","clientId":"orders"}"""
  private val secret           = """{"type":"secret","value":"abc"}"""
  private val mapper           =
    ProtocolMapper(Some("m1"), "plant", protocolMapper = "oidc-usermodel-attribute-mapper", config = Map("claim.name" -> "plant"))
  private val mapperFields     =
    """"name":"plant","protocol":"openid-connect","protocolMapper":"oidc-usermodel-attribute-mapper","config":{"claim.name":"plant"}"""
  private val invoice          = AuthorizationResource(name = "invoice", scopes = List(AuthorizationScope(name = "view")))
  private val invoiceJson      = """{"_id":"r1","name":"invoice"}"""
  private val scopeJson        = """{"id":"s1","name":"view"}"""
  private val clerks           = Policy("clerks", PolicyRule.Role(List(PolicyRole("clerk", required = true))))
  private val clerksJson       = """{"id":"p1","name":"clerks","type":"role","roles":[]}"""
  private val clerksSummary    = """{"id":"p1","name":"clerks","type":"role"}"""
  private val viewInvoices     = Policy(
    "view invoices",
    PolicyRule.ScopePermission(List("invoice"), List("view"), policies = List("clerks")),
    decisionStrategy = DecisionStrategy.Affirmative
  )
  private val viewInvoicesJson = """{"id":"x1","name":"view invoices","type":"scope"}"""
  private val acme             = OrganizationId("acme")
  private val acmeJson         = """{"id":"acme","name":"Acme"}"""
  private val annJson          = """{"id":"u1","username":"ann","membershipType":"MANAGED"}"""
  private val invitationJson   = """{"id":"i1","organizationId":"acme","email":"bob@acme.example","status":"PENDING"}"""
  private val engineering      = GroupId("g1")
  private val engineeringJson  = """{"id":"g1","name":"engineering","path":"/engineering"}"""
  private val mapperJson       = s"""{"id":"m1",$mapperFields}"""
  private val group            = """{"id":"g1","name":"staff"}"""
  private val roles            = """[{"id":"r1","name":"clerk","composite":false,"clientRole":false,"attributes":{}}]"""

  private val routes: List[Route] = List(
    Route(
      "count users with filters only",
      _.users.count(UserQuery(email = Some("a@b.c"), briefRepresentation = Some(true))),
      ("GET", "/admin/realms/shop/users/count", "email=a%40b.c", "", None),
      "3"
    ),
    Route(
      "read a user with its profile",
      _.users.get(user, profileMetadata = true),
      ("GET", "/admin/realms/shop/users/u1", "userProfileMetadata=true", "", None),
      """{"id":"u1","username":"ann"}"""
    ),
    Route("delete a user", _.users.delete(user), ("DELETE", "/admin/realms/shop/users/u1", "", "", None)),
    Route(
      "send the verification e-mail",
      _.users.sendVerifyEmail(user, Some("shop-ui"), Some("https://shop.example.com/"), Some(10.minutes)),
      (
        "PUT",
        "/admin/realms/shop/users/u1/send-verify-email",
        "client_id=shop-ui&redirect_uri=https%3A//shop.example.com/&lifespan=600",
        "",
        None
      )
    ),
    Route("read the sessions", _.users.sessions(user), ("GET", "/admin/realms/shop/users/u1/sessions", "", "", None)),
    Route("read the credentials", _.users.credentials(user), ("GET", "/admin/realms/shop/users/u1/credentials", "", "", None)),
    Route(
      "delete a credential",
      _.users.deleteCredential(user, "cr1"),
      ("DELETE", "/admin/realms/shop/users/u1/credentials/cr1", "", "", None)
    ),
    Route(
      "label a credential with plain text",
      _.users.labelCredential(user, "cr1", "Yubikey 5"),
      ("PUT", "/admin/realms/shop/users/u1/credentials/cr1/userLabel", "", "Yubikey 5", Some("text/plain"))
    ),
    Route(
      "read the linked identities",
      _.users.federatedIdentities(user),
      ("GET", "/admin/realms/shop/users/u1/federated-identity", "", "", None)
    ),
    Route(
      "link an identity",
      _.users.linkIdentity(user, FederatedIdentity("google", "g-123", "ann@gmail.com")),
      (
        "POST",
        "/admin/realms/shop/users/u1/federated-identity/google",
        "",
        """{"identityProvider":"google","userId":"g-123","userName":"ann@gmail.com"}""",
        json
      )
    ),
    Route(
      "unlink an identity",
      _.users.unlinkIdentity(user, "google"),
      ("DELETE", "/admin/realms/shop/users/u1/federated-identity/google", "", "", None)
    ),
    Route(
      "read the groups of a user",
      _.users.groups(user, Some("parts"), Page.of(0, 20), brief = false),
      ("GET", "/admin/realms/shop/users/u1/groups", "search=parts&briefRepresentation=false&first=0&max=20", "", None)
    ),
    Route(
      "leave a group",
      _.users.leaveGroup(user, GroupId("g1")),
      ("DELETE", "/admin/realms/shop/users/u1/groups/g1", "", "", None)
    ),
    Route(
      "read all role mappings",
      _.users.roles(user).all,
      ("GET", "/admin/realms/shop/users/u1/role-mappings", "", "", None),
      "{}"
    ),
    Route(
      "read the realm roles granted",
      _.users.roles(user).realmRoles,
      ("GET", "/admin/realms/shop/users/u1/role-mappings/realm", "", "", None)
    ),
    Route(
      "read the effective realm roles in full",
      _.users.roles(user).effectiveRealmRoles(brief = false),
      ("GET", "/admin/realms/shop/users/u1/role-mappings/realm/composite", "briefRepresentation=false", "", None)
    ),
    Route(
      "read the realm roles that can be granted",
      _.users.roles(user).availableRealmRoles,
      ("GET", "/admin/realms/shop/users/u1/role-mappings/realm/available", "", "", None)
    ),
    Route(
      "revoke realm roles",
      _.users.roles(user).revokeRealm(List(clerk)),
      ("DELETE", "/admin/realms/shop/users/u1/role-mappings/realm", "", roles, json)
    ),
    Route(
      "read the client roles granted",
      _.users.roles(user).clientRoles(c1),
      ("GET", "/admin/realms/shop/users/u1/role-mappings/clients/c1", "", "", None)
    ),
    Route(
      "read the effective client roles",
      _.users.roles(user).effectiveClientRoles(c1),
      ("GET", "/admin/realms/shop/users/u1/role-mappings/clients/c1/composite", "briefRepresentation=true", "", None)
    ),
    Route(
      "read the client roles that can be granted",
      _.users.roles(user).availableClientRoles(c1),
      ("GET", "/admin/realms/shop/users/u1/role-mappings/clients/c1/available", "", "", None)
    ),
    Route(
      "revoke client roles",
      _.users.roles(user).revokeClient(c1, List(clerk)),
      ("DELETE", "/admin/realms/shop/users/u1/role-mappings/clients/c1", "", roles, json)
    ),
    Route("delete a realm role", _.roles.delete("clerk"), ("DELETE", "/admin/realms/shop/roles/clerk", "", "", None)),
    Route(
      "read the composites",
      _.roles.composites("manager"),
      ("GET", "/admin/realms/shop/roles/manager/composites", "", "", None)
    ),
    Route(
      "read the realm composites",
      _.roles.realmComposites("manager"),
      ("GET", "/admin/realms/shop/roles/manager/composites/realm", "", "", None)
    ),
    Route(
      "read the client composites",
      _.roles.clientComposites("manager", c1),
      ("GET", "/admin/realms/shop/roles/manager/composites/clients/c1", "", "", None)
    ),
    Route(
      "remove composites",
      _.roles.removeComposites("manager", List(clerk)),
      ("DELETE", "/admin/realms/shop/roles/manager/composites", "", roles, json)
    ),
    Route(
      "read the users of a role",
      _.roles.users("clerk", Page.of(10, 5)),
      ("GET", "/admin/realms/shop/roles/clerk/users", "briefRepresentation=true&first=10&max=5", "", None)
    ),
    Route(
      "read the groups of a role",
      _.roles.groups("clerk", brief = false),
      ("GET", "/admin/realms/shop/roles/clerk/groups", "briefRepresentation=false", "", None)
    ),
    Route(
      "read a client role",
      _.clientRoles(c1).get("refund"),
      ("GET", "/admin/realms/shop/clients/c1/roles/refund", "", "", None),
      role
    ),
    Route("read a role by id", _.rolesById.get(RoleId("r1")), ("GET", "/admin/realms/shop/roles-by-id/r1", "", "", None), role),
    Route(
      "change a role by id",
      _.rolesById.update(RoleId("r1"), RoleChange(name = Some("cashier"))),
      ("PUT", "/admin/realms/shop/roles-by-id/r1", "", """{"name":"cashier"}""", json)
    ),
    Route(
      "read the composites of a role by id",
      _.rolesById.composites(RoleId("r2"), Some("cl"), Page.of(0, 10)),
      ("GET", "/admin/realms/shop/roles-by-id/r2/composites", "search=cl&first=0&max=10", "", None)
    ),
    Route(
      "add composites by id",
      _.rolesById.addComposites(RoleId("r2"), List(clerk)),
      ("POST", "/admin/realms/shop/roles-by-id/r2/composites", "", roles, json)
    ),
    Route(
      "remove composites by id",
      _.rolesById.removeComposites(RoleId("r2"), List(clerk)),
      ("DELETE", "/admin/realms/shop/roles-by-id/r2/composites", "", roles, json)
    ),
    Route(
      "search top groups by name and attributes",
      _.groups.list(
        GroupQuery(search = Some("staff"), attributes = Map("plant" -> "7"), populateHierarchy = Some(false)),
        Page.of(0, 10)
      ),
      ("GET", "/admin/realms/shop/groups", "search=staff&q=plant%3A7&populateHierarchy=false&first=0&max=10", "", None)
    ),
    Route(
      "count top groups",
      _.groups.count(Some("st"), top = true),
      ("GET", "/admin/realms/shop/groups/count", "search=st&top=true", "", None),
      """{"count":2}"""
    ),
    Route("read a group", _.groups.get(GroupId("g1")), ("GET", "/admin/realms/shop/groups/g1", "", "", None), group),
    Route(
      "read a group by its path",
      _.groups.byPath("/staff/parts desk"),
      ("GET", "/admin/realms/shop/group-by-path/staff/parts%20desk", "", "", None),
      group
    ),
    Route(
      "change a group",
      _.groups.update(GroupId("g1"), GroupChange(description = Some("Front desk"))),
      ("PUT", "/admin/realms/shop/groups/g1", "", """{"description":"Front desk"}""", json)
    ),
    Route("delete a group", _.groups.delete(GroupId("g1")), ("DELETE", "/admin/realms/shop/groups/g1", "", "", None)),
    Route(
      "read the subgroups",
      _.groups.children(GroupId("g1"), GroupQuery(subGroupsCount = Some(true))),
      ("GET", "/admin/realms/shop/groups/g1/children", "subGroupsCount=true", "", None)
    ),
    Route(
      "move a group under another",
      _.groups.move(GroupId("g2"), GroupId("g1")),
      ("POST", "/admin/realms/shop/groups/g1/children", "", """{"id":"g2"}""", json)
    ),
    Route(
      "read the members",
      _.groups.members(GroupId("g1"), Page.of(0, 50)),
      ("GET", "/admin/realms/shop/groups/g1/members", "briefRepresentation=true&first=0&max=50", "", None)
    ),
    Route(
      "grant realm roles to a group",
      _.groups.roles(GroupId("g1")).grantRealm(List(clerk)),
      ("POST", "/admin/realms/shop/groups/g1/role-mappings/realm", "", roles, json)
    ),
    Route(
      "read the management permissions of a group",
      _.groups.managementPermissions(GroupId("g1")),
      ("GET", "/admin/realms/shop/groups/g1/management/permissions", "", "", None),
      """{"enabled":false}"""
    ),
    Route(
      "enable the management permissions of a group",
      _.groups.manage(GroupId("g1"), enabled = true),
      ("PUT", "/admin/realms/shop/groups/g1/management/permissions", "", """{"enabled":true,"scopePermissions":{}}""", json),
      """{"enabled":true}"""
    ),
    Route(
      "enable the management permissions of the users",
      _.users.manage(enabled = true),
      ("PUT", "/admin/realms/shop/users-management-permissions", "", """{"enabled":true,"scopePermissions":{}}""", json),
      """{"enabled":true}"""
    ),
    Route(
      "read the management permissions of the users",
      _.users.managementPermissions,
      ("GET", "/admin/realms/shop/users-management-permissions", "", "", None),
      """{"enabled":false}"""
    ),
    Route(
      "read the management permissions of a role",
      _.roles.managementPermissions("clerk"),
      ("GET", "/admin/realms/shop/roles/clerk/management/permissions", "", "", None),
      """{"enabled":false}"""
    ),
    Route(
      "enable the management permissions of a role",
      _.roles.manage("clerk", enabled = false),
      ("PUT", "/admin/realms/shop/roles/clerk/management/permissions", "", """{"enabled":false,"scopePermissions":{}}""", json),
      """{"enabled":false}"""
    ),
    Route("read the realm", _.get, ("GET", "/admin/realms/shop", "", "", None), """{"realm":"shop"}"""),
    Route(
      "change the realm",
      _.update(RealmChange(registrationAllowed = Some(true), accessTokenLifespan = Some(300))),
      ("PUT", "/admin/realms/shop", "", """{"accessTokenLifespan":300,"registrationAllowed":true}""", json)
    ),
    Route("delete the realm", _.delete, ("DELETE", "/admin/realms/shop", "", "", None)),
    Route(
      "read user events by types and days",
      _.events(EventQuery(types = List(EventType.Login, EventType.LoginError), dateFrom = Some("2026-12-01")), Page.of(0, 100)),
      ("GET", "/admin/realms/shop/events", "type=LOGIN&type=LOGIN_ERROR&dateFrom=2026-12-01&first=0&max=100", "", None)
    ),
    Route("clear the user events", _.clearEvents, ("DELETE", "/admin/realms/shop/events", "", "", None)),
    Route(
      "read admin events by operation and resource",
      _.adminEvents(AdminEventQuery(
        operationTypes = List(OperationType.Create),
        resourceTypes  = List(AdminResourceType.User),
        resourcePath   = Some("users/*")
      )),
      ("GET", "/admin/realms/shop/admin-events", "operationTypes=CREATE&resourceTypes=USER&resourcePath=users/%2A", "", None)
    ),
    Route("clear the admin events", _.clearAdminEvents, ("DELETE", "/admin/realms/shop/admin-events", "", "", None)),
    Route("read the events config", _.eventsConfig, ("GET", "/admin/realms/shop/events/config", "", "", None), "{}"),
    Route(
      "set the events config",
      _.updateEventsConfig(EventsConfig(eventsEnabled = true, eventsListeners = List("jboss-logging"))),
      (
        "PUT",
        "/admin/realms/shop/events/config",
        "",
        """{"eventsEnabled":true,"eventsListeners":["jboss-logging"],"enabledEventTypes":[],"adminEventsEnabled":false,"adminEventsDetailsEnabled":false}""",
        json
      )
    ),
    Route("read the default groups", _.defaultGroups, ("GET", "/admin/realms/shop/default-groups", "", "", None)),
    Route("add a default group", _.addDefaultGroup(GroupId("g1")), ("PUT", "/admin/realms/shop/default-groups/g1", "", "", None)),
    Route(
      "remove a default group",
      _.removeDefaultGroup(GroupId("g1")),
      ("DELETE", "/admin/realms/shop/default-groups/g1", "", "", None)
    ),
    Route("read the keys", _.keys, ("GET", "/admin/realms/shop/keys", "", "", None), "{}"),
    Route("log out all sessions", _.logoutAll, ("POST", "/admin/realms/shop/logout-all", "", "", None), "{}"),
    Route(
      "search clients by clientId and attributes",
      _.clients.list(ClientQuery(clientId = Some("ord"), search = Some(true), attributes = Map("tier" -> "gold")), Page.of(0, 20)),
      ("GET", "/admin/realms/shop/clients", "clientId=ord&search=true&q=tier%3Agold&first=0&max=20", "", None)
    ),
    Route(
      "find a client by its clientId",
      _.clients.find("orders"),
      ("GET", "/admin/realms/shop/clients", "clientId=orders", "", None)
    ),
    Route("read a client", _.clients.get(c1), ("GET", "/admin/realms/shop/clients/c1", "", "", None), client),
    Route(
      "change a client",
      _.clients.update(
        c1,
        ClientChange(
          redirectUris = Some(List("https://shop.example.com/*")),
          attributes   = Some(Map("pkce.code.challenge.method" -> "S256"))
        )
      ),
      (
        "PUT",
        "/admin/realms/shop/clients/c1",
        "",
        """{"redirectUris":["https://shop.example.com/*"],"attributes":{"pkce.code.challenge.method":"S256"}}""",
        json
      )
    ),
    Route("delete a client", _.clients.delete(c1), ("DELETE", "/admin/realms/shop/clients/c1", "", "", None)),
    Route("read the secret", _.clients.secret(c1), ("GET", "/admin/realms/shop/clients/c1/client-secret", "", "", None), secret),
    Route(
      "regenerate the secret",
      _.clients.regenerateSecret(c1),
      ("POST", "/admin/realms/shop/clients/c1/client-secret", "", "", None),
      secret
    ),
    Route(
      "read the rotated secret",
      _.clients.rotatedSecret(c1),
      ("GET", "/admin/realms/shop/clients/c1/client-secret/rotated", "", "", None),
      secret
    ),
    Route(
      "invalidate the rotated secret",
      _.clients.invalidateRotatedSecret(c1),
      ("DELETE", "/admin/realms/shop/clients/c1/client-secret/rotated", "", "", None)
    ),
    Route(
      "read a certificate",
      _.clients.certificate(c1, "jwt.credential"),
      ("GET", "/admin/realms/shop/clients/c1/certificates/jwt.credential", "", "", None),
      "{}"
    ),
    Route(
      "generate a certificate",
      _.clients.generateCertificate(c1, "jwt.credential"),
      ("POST", "/admin/realms/shop/clients/c1/certificates/jwt.credential/generate", "", "", None),
      "{}"
    ),
    Route(
      "read the default scopes of a client",
      _.clients.defaultScopes(c1),
      ("GET", "/admin/realms/shop/clients/c1/default-client-scopes", "", "", None)
    ),
    Route(
      "add a default scope to a client",
      _.clients.addDefaultScope(c1, scope),
      ("PUT", "/admin/realms/shop/clients/c1/default-client-scopes/s1", "", "", None)
    ),
    Route(
      "remove a default scope of a client",
      _.clients.removeDefaultScope(c1, scope),
      ("DELETE", "/admin/realms/shop/clients/c1/default-client-scopes/s1", "", "", None)
    ),
    Route(
      "read the optional scopes of a client",
      _.clients.optionalScopes(c1),
      ("GET", "/admin/realms/shop/clients/c1/optional-client-scopes", "", "", None)
    ),
    Route(
      "add an optional scope to a client",
      _.clients.addOptionalScope(c1, scope),
      ("PUT", "/admin/realms/shop/clients/c1/optional-client-scopes/s1", "", "", None)
    ),
    Route(
      "remove an optional scope of a client",
      _.clients.removeOptionalScope(c1, scope),
      ("DELETE", "/admin/realms/shop/clients/c1/optional-client-scopes/s1", "", "", None)
    ),
    Route(
      "read the service account",
      _.clients.serviceAccount(c1),
      ("GET", "/admin/realms/shop/clients/c1/service-account-user", "", "", None),
      """{"id":"sa1","username":"service-account-orders"}"""
    ),
    Route(
      "read the sessions of a client",
      _.clients.sessions(c1, Page.of(0, 10)),
      ("GET", "/admin/realms/shop/clients/c1/user-sessions", "first=0&max=10", "", None)
    ),
    Route(
      "read the offline sessions of a client",
      _.clients.offlineSessions(c1),
      ("GET", "/admin/realms/shop/clients/c1/offline-sessions", "", "", None)
    ),
    Route(
      "count the sessions of a client",
      _.clients.sessionCount(c1),
      ("GET", "/admin/realms/shop/clients/c1/session-count", "", "", None),
      """{"count":4}"""
    ),
    Route(
      "count the offline sessions of a client",
      _.clients.offlineSessionCount(c1),
      ("GET", "/admin/realms/shop/clients/c1/offline-session-count", "", "", None),
      """{"count":1}"""
    ),
    Route(
      "push a revocation",
      _.clients.pushRevocation(c1),
      ("POST", "/admin/realms/shop/clients/c1/push-revocation", "", "", None),
      "{}"
    ),
    Route(
      "read the scope mappings of a client",
      _.clients.scopeMappings(c1).all,
      ("GET", "/admin/realms/shop/clients/c1/scope-mappings", "", "", None),
      "{}"
    ),
    Route(
      "map a client role into the tokens of a client",
      _.clients.scopeMappings(c1).grantClient(ClientUuid("c2"), List(clerk)),
      ("POST", "/admin/realms/shop/clients/c1/scope-mappings/clients/c2", "", roles, json)
    ),
    Route(
      "evaluate the mappers of a client",
      _.clients.evaluateMappers(c1, "openid email"),
      ("GET", "/admin/realms/shop/clients/c1/evaluate-scopes/protocol-mappers", "scope=openid%20email", "", None)
    ),
    Route(
      "generate an example access token",
      _.clients.exampleAccessToken(c1, "u1", audience = Some("orders")),
      (
        "GET",
        "/admin/realms/shop/clients/c1/evaluate-scopes/generate-example-access-token",
        "userId=u1&scope=openid&audience=orders",
        "",
        None
      ),
      "{}"
    ),
    Route(
      "read the management permissions of a client",
      _.clients.managementPermissions(c1),
      ("GET", "/admin/realms/shop/clients/c1/management/permissions", "", "", None),
      """{"enabled":false}"""
    ),
    Route(
      "enable the management permissions of a client",
      _.clients.manage(c1, enabled = true),
      ("PUT", "/admin/realms/shop/clients/c1/management/permissions", "", """{"enabled":true,"scopePermissions":{}}""", json),
      """{"enabled":true}"""
    ),
    Route(
      "read the initial access tokens",
      _.clients.initialAccessTokens,
      ("GET", "/admin/realms/shop/clients-initial-access", "", "", None)
    ),
    Route(
      "create an initial access token",
      _.clients.createInitialAccessToken(NewInitialAccessToken(expiration = 3600, count = 5)),
      ("POST", "/admin/realms/shop/clients-initial-access", "", """{"expiration":3600,"count":5,"webOrigins":[]}""", json),
      """{"id":"t1"}"""
    ),
    Route(
      "delete an initial access token",
      _.clients.deleteInitialAccessToken("t1"),
      ("DELETE", "/admin/realms/shop/clients-initial-access/t1", "", "", None)
    ),
    Route(
      "read the mappers of a client",
      _.clients.mappers(c1).list,
      ("GET", "/admin/realms/shop/clients/c1/protocol-mappers/models", "", "", None)
    ),
    Route(
      "read the mappers of a protocol",
      _.clients.mappers(c1).ofProtocol(Protocol.Saml),
      ("GET", "/admin/realms/shop/clients/c1/protocol-mappers/protocol/saml", "", "", None)
    ),
    Route(
      "read a mapper",
      _.clients.mappers(c1).get("m1"),
      ("GET", "/admin/realms/shop/clients/c1/protocol-mappers/models/m1", "", "", None),
      mapperJson
    ),
    Route(
      "change a mapper with its id",
      _.clients.mappers(c1).update("m1", mapper),
      ("PUT", "/admin/realms/shop/clients/c1/protocol-mappers/models/m1", "", mapperJson, json)
    ),
    Route(
      "delete a mapper",
      _.clients.mappers(c1).delete("m1"),
      ("DELETE", "/admin/realms/shop/clients/c1/protocol-mappers/models/m1", "", "", None)
    ),
    Route(
      "create several mappers without ids",
      _.clientScopes.mappers(scope).createAll(List(mapper)),
      ("POST", "/admin/realms/shop/client-scopes/s1/protocol-mappers/add-models", "", s"[{$mapperFields}]", json)
    ),
    Route("read the client scopes", _.clientScopes.list, ("GET", "/admin/realms/shop/client-scopes", "", "", None)),
    Route(
      "read a client scope",
      _.clientScopes.get(scope),
      ("GET", "/admin/realms/shop/client-scopes/s1", "", "", None),
      """{"id":"s1","name":"plant"}"""
    ),
    Route(
      "change a client scope",
      _.clientScopes.update(scope, ClientScopeChange(description = Some("Plant claim"))),
      ("PUT", "/admin/realms/shop/client-scopes/s1", "", """{"description":"Plant claim"}""", json)
    ),
    Route("delete a client scope", _.clientScopes.delete(scope), ("DELETE", "/admin/realms/shop/client-scopes/s1", "", "", None)),
    Route(
      "map a realm role into a client scope",
      _.clientScopes.scopeMappings(scope).grantRealm(List(clerk)),
      ("POST", "/admin/realms/shop/client-scopes/s1/scope-mappings/realm", "", roles, json)
    ),
    Route(
      "read the realm default scopes",
      _.clientScopes.realmDefaults,
      ("GET", "/admin/realms/shop/default-default-client-scopes", "", "", None)
    ),
    Route(
      "add a realm default scope",
      _.clientScopes.addRealmDefault(scope),
      ("PUT", "/admin/realms/shop/default-default-client-scopes/s1", "", "", None)
    ),
    Route(
      "remove a realm default scope",
      _.clientScopes.removeRealmDefault(scope),
      ("DELETE", "/admin/realms/shop/default-default-client-scopes/s1", "", "", None)
    ),
    Route(
      "read the realm optional scopes",
      _.clientScopes.realmOptionals,
      ("GET", "/admin/realms/shop/default-optional-client-scopes", "", "", None)
    ),
    Route(
      "add a realm optional scope",
      _.clientScopes.addRealmOptional(scope),
      ("PUT", "/admin/realms/shop/default-optional-client-scopes/s1", "", "", None)
    ),
    Route(
      "remove a realm optional scope",
      _.clientScopes.removeRealmOptional(scope),
      ("DELETE", "/admin/realms/shop/default-optional-client-scopes/s1", "", "", None)
    ),
    Route(
      "search identity providers",
      _.identityProviders.list(IdentityProviderQuery(search = Some("goo"), realmOnly = Some(true)), Page.of(0, 10)),
      ("GET", "/admin/realms/shop/identity-provider/instances", "search=goo&realmOnly=true&first=0&max=10", "", None)
    ),
    Route(
      "create an identity provider",
      _.identityProviders.create(IdentityProvider("google", "google", config = Map("clientId" -> "g-1"))),
      (
        "POST",
        "/admin/realms/shop/identity-provider/instances",
        "",
        """{"alias":"google","providerId":"google","enabled":true,"trustEmail":false,"storeToken":false,"addReadTokenRoleOnCreate":false,"authenticateByDefault":false,"linkOnly":false,"hideOnLogin":false,"config":{"clientId":"g-1"},"types":[],"organizationLinks":[]}""",
        json
      )
    ),
    Route(
      "read an identity provider",
      _.identityProviders.get("google"),
      ("GET", "/admin/realms/shop/identity-provider/instances/google", "", "", None),
      """{"alias":"google","providerId":"google","enabled":true,"trustEmail":false,"storeToken":false,"addReadTokenRoleOnCreate":false,"authenticateByDefault":false,"linkOnly":false,"hideOnLogin":false,"config":{"clientId":"g-1"},"types":[],"organizationLinks":[]}"""
    ),
    Route(
      "replace an identity provider",
      _.identityProviders.update("google", IdentityProvider("google", "google", config = Map("clientId" -> "g-1"))),
      (
        "PUT",
        "/admin/realms/shop/identity-provider/instances/google",
        "",
        """{"alias":"google","providerId":"google","enabled":true,"trustEmail":false,"storeToken":false,"addReadTokenRoleOnCreate":false,"authenticateByDefault":false,"linkOnly":false,"hideOnLogin":false,"config":{"clientId":"g-1"},"types":[],"organizationLinks":[]}""",
        json
      )
    ),
    Route(
      "delete an identity provider",
      _.identityProviders.delete("google"),
      ("DELETE", "/admin/realms/shop/identity-provider/instances/google", "", "", None)
    ),
    Route(
      "import the settings of a provider from its discovery document",
      _.identityProviders.importConfig("oidc", "https://login.example.com/.well-known/openid-configuration"),
      (
        "POST",
        "/admin/realms/shop/identity-provider/import-config",
        "",
        """{"providerId":"oidc","fromUrl":"https://login.example.com/.well-known/openid-configuration"}""",
        json
      ),
      "{}"
    ),
    Route(
      "export an identity provider",
      _.identityProviders.exported("saml-idp", Some("saml-sp-descriptor")),
      ("GET", "/admin/realms/shop/identity-provider/instances/saml-idp/export", "format=saml-sp-descriptor", "", None),
      "<xml/>"
    ),
    Route(
      "reload the keys of a provider",
      _.identityProviders.reloadKeys("google"),
      ("GET", "/admin/realms/shop/identity-provider/instances/google/reload-keys", "", "", None),
      "true"
    ),
    Route(
      "describe a provider type",
      _.identityProviders.providerType("oidc"),
      ("GET", "/admin/realms/shop/identity-provider/providers/oidc", "", "", None),
      "{}"
    ),
    Route(
      "read the mapper types of a provider",
      _.identityProviders.mapperTypes("google"),
      ("GET", "/admin/realms/shop/identity-provider/instances/google/mapper-types", "", "", None),
      "{}"
    ),
    Route(
      "read the mappers of a provider",
      _.identityProviders.mappers("google"),
      ("GET", "/admin/realms/shop/identity-provider/instances/google/mappers", "", "", None)
    ),
    Route(
      "read a provider mapper",
      _.identityProviders.mapper("google", "m1"),
      ("GET", "/admin/realms/shop/identity-provider/instances/google/mappers/m1", "", "", None),
      """{"id":"m1","name":"dept","identityProviderAlias":"google","identityProviderMapper":"oidc-user-attribute-idp-mapper","config":{"claim":"dept"}}"""
    ),
    Route(
      "replace a provider mapper",
      _.identityProviders.updateMapper(
        "google",
        "m1",
        IdentityProviderMapper(Some("x"), "dept", "google", "oidc-user-attribute-idp-mapper", Map("claim" -> "dept"))
      ),
      (
        "PUT",
        "/admin/realms/shop/identity-provider/instances/google/mappers/m1",
        "",
        """{"id":"m1","name":"dept","identityProviderAlias":"google","identityProviderMapper":"oidc-user-attribute-idp-mapper","config":{"claim":"dept"}}""",
        json
      )
    ),
    Route(
      "delete a provider mapper",
      _.identityProviders.deleteMapper("google", "m1"),
      ("DELETE", "/admin/realms/shop/identity-provider/instances/google/mappers/m1", "", "", None)
    ),
    Route(
      "read the management permissions of a provider",
      _.identityProviders.managementPermissions("google"),
      ("GET", "/admin/realms/shop/identity-provider/instances/google/management/permissions", "", "", None),
      """{"enabled":false}"""
    ),
    Route(
      "enable the management permissions of a provider",
      _.identityProviders.manage("google", enabled = true),
      (
        "PUT",
        "/admin/realms/shop/identity-provider/instances/google/management/permissions",
        "",
        """{"enabled":true,"scopePermissions":{}}""",
        json
      ),
      """{"enabled":true}"""
    ),
    Route("read the flows", _.authentication.flowList, ("GET", "/admin/realms/shop/authentication/flows", "", "", None)),
    Route(
      "read a flow",
      _.authentication.flow("f1"),
      ("GET", "/admin/realms/shop/authentication/flows/f1", "", "", None),
      """{"alias":"browser"}"""
    ),
    Route(
      "change a flow",
      _.authentication.updateFlow("f1", AuthenticationFlow(alias = "browser otp", description = Some("With OTP"))),
      (
        "PUT",
        "/admin/realms/shop/authentication/flows/f1",
        "",
        """{"id":"f1","alias":"browser otp","description":"With OTP","providerId":"basic-flow","topLevel":true,"builtIn":false,"authenticationExecutions":[]}""",
        json
      )
    ),
    Route(
      "delete a flow",
      _.authentication.deleteFlow("f1"),
      ("DELETE", "/admin/realms/shop/authentication/flows/f1", "", "", None)
    ),
    Route(
      "copy a flow",
      _.authentication.copyFlow("browser", "browser otp"),
      ("POST", "/admin/realms/shop/authentication/flows/browser/copy", "", """{"newName":"browser otp"}""", json)
    ),
    Route(
      "read the executions of a flow",
      _.authentication.executions("browser otp"),
      ("GET", "/admin/realms/shop/authentication/flows/browser%20otp/executions", "", "", None)
    ),
    Route(
      "change the requirement of an execution",
      _.authentication.updateExecution("browser otp", ExecutionInfo("e1", requirement = Some(AuthenticationRequirement.Required))),
      (
        "PUT",
        "/admin/realms/shop/authentication/flows/browser%20otp/executions",
        "",
        """{"id":"e1","requirement":"REQUIRED","requirementChoices":[],"configurable":false,"authenticationFlow":false,"level":0,"index":0}""",
        json
      )
    ),
    Route(
      "read an execution",
      _.authentication.execution("e1"),
      ("GET", "/admin/realms/shop/authentication/executions/e1", "", "", None),
      "{}"
    ),
    Route(
      "delete an execution",
      _.authentication.deleteExecution("e1"),
      ("DELETE", "/admin/realms/shop/authentication/executions/e1", "", "", None)
    ),
    Route(
      "raise an execution",
      _.authentication.raiseExecution("e1"),
      ("POST", "/admin/realms/shop/authentication/executions/e1/raise-priority", "", "", None)
    ),
    Route(
      "lower an execution",
      _.authentication.lowerExecution("e1"),
      ("POST", "/admin/realms/shop/authentication/executions/e1/lower-priority", "", "", None)
    ),
    Route(
      "read authenticator settings",
      _.authentication.config("c9"),
      ("GET", "/admin/realms/shop/authentication/config/c9", "", "", None),
      """{"alias":"otp"}"""
    ),
    Route(
      "replace authenticator settings",
      _.authentication.updateConfig("c9", AuthenticatorConfig(alias = "otp", config = Map("otpType" -> "totp"))),
      ("PUT", "/admin/realms/shop/authentication/config/c9", "", """{"id":"c9","alias":"otp","config":{"otpType":"totp"}}""", json)
    ),
    Route(
      "delete authenticator settings",
      _.authentication.deleteConfig("c9"),
      ("DELETE", "/admin/realms/shop/authentication/config/c9", "", "", None)
    ),
    Route(
      "describe the settings of an authenticator",
      _.authentication.configDescription("auth-otp-form"),
      ("GET", "/admin/realms/shop/authentication/config-description/auth-otp-form", "", "", None),
      "{}"
    ),
    Route(
      "describe the settings of client authenticators",
      _.authentication.perClientConfigDescription,
      ("GET", "/admin/realms/shop/authentication/per-client-config-description", "", "", None),
      "{}"
    ),
    Route(
      "read the authenticators",
      _.authentication.authenticatorProviders,
      ("GET", "/admin/realms/shop/authentication/authenticator-providers", "", "", None)
    ),
    Route(
      "read the client authenticators",
      _.authentication.clientAuthenticatorProviders,
      ("GET", "/admin/realms/shop/authentication/client-authenticator-providers", "", "", None)
    ),
    Route(
      "read the forms",
      _.authentication.formProviders,
      ("GET", "/admin/realms/shop/authentication/form-providers", "", "", None)
    ),
    Route(
      "read the form actions",
      _.authentication.formActionProviders,
      ("GET", "/admin/realms/shop/authentication/form-action-providers", "", "", None)
    ),
    Route(
      "read the required actions",
      _.requiredActions.list,
      ("GET", "/admin/realms/shop/authentication/required-actions", "", "", None)
    ),
    Route(
      "read a required action",
      _.requiredActions.get(RequiredActionAlias.UpdatePassword),
      ("GET", "/admin/realms/shop/authentication/required-actions/UPDATE_PASSWORD", "", "", None),
      """{"alias":"UPDATE_PASSWORD","name":"Update Password"}"""
    ),
    Route(
      "change a required action",
      _.requiredActions.update(
        RequiredActionAlias.ConfigureTotp,
        RequiredAction(RequiredActionAlias.Other("other"), "Configure OTP", defaultAction = true)
      ),
      (
        "PUT",
        "/admin/realms/shop/authentication/required-actions/CONFIGURE_TOTP",
        "",
        """{"alias":"CONFIGURE_TOTP","name":"Configure OTP","enabled":true,"defaultAction":true,"config":{}}""",
        json
      )
    ),
    Route(
      "delete a required action",
      _.requiredActions.delete(RequiredActionAlias.Other("TERMS")),
      ("DELETE", "/admin/realms/shop/authentication/required-actions/TERMS", "", "", None)
    ),
    Route(
      "read the unregistered required actions",
      _.requiredActions.unregistered,
      ("GET", "/admin/realms/shop/authentication/unregistered-required-actions", "", "", None)
    ),
    Route(
      "register a required action",
      _.requiredActions.register(RequiredActionAlias.TermsAndConditions, "Terms"),
      (
        "POST",
        "/admin/realms/shop/authentication/register-required-action",
        "",
        """{"providerId":"TERMS_AND_CONDITIONS","name":"Terms"}""",
        json
      )
    ),
    Route(
      "raise a required action",
      _.requiredActions.raise(RequiredActionAlias.Other("TERMS")),
      ("POST", "/admin/realms/shop/authentication/required-actions/TERMS/raise-priority", "", "", None)
    ),
    Route(
      "lower a required action",
      _.requiredActions.lower(RequiredActionAlias.Other("TERMS")),
      ("POST", "/admin/realms/shop/authentication/required-actions/TERMS/lower-priority", "", "", None)
    ),
    Route(
      "read the settings of a required action",
      _.requiredActions.config(RequiredActionAlias.UpdatePassword),
      ("GET", "/admin/realms/shop/authentication/required-actions/UPDATE_PASSWORD/config", "", "", None),
      "{}"
    ),
    Route(
      "replace the settings of a required action",
      _.requiredActions.updateConfig(RequiredActionAlias.UpdatePassword, RequiredActionConfig(Map("max_auth_age" -> "300"))),
      (
        "PUT",
        "/admin/realms/shop/authentication/required-actions/UPDATE_PASSWORD/config",
        "",
        """{"config":{"max_auth_age":"300"}}""",
        json
      )
    ),
    Route(
      "delete the settings of a required action",
      _.requiredActions.deleteConfig(RequiredActionAlias.UpdatePassword),
      ("DELETE", "/admin/realms/shop/authentication/required-actions/UPDATE_PASSWORD/config", "", "", None)
    ),
    Route(
      "describe the settings of a required action",
      _.requiredActions.configDescription(RequiredActionAlias.UpdatePassword),
      ("GET", "/admin/realms/shop/authentication/required-actions/UPDATE_PASSWORD/config-description", "", "", None),
      "{}"
    ),
    Route(
      "search components by kind and parent",
      _.components.list(ComponentQuery(parent = Some("r1"), `type` = Some("org.keycloak.keys.KeyProvider"))),
      ("GET", "/admin/realms/shop/components", "parent=r1&type=org.keycloak.keys.KeyProvider", "", None)
    ),
    Route(
      "read a component",
      _.components.get("k1"),
      ("GET", "/admin/realms/shop/components/k1", "", "", None),
      """{"name":"rsa","providerId":"rsa-generated","providerType":"org.keycloak.keys.KeyProvider"}"""
    ),
    Route(
      "replace a component",
      _.components.update(
        "k1",
        Component(
          name         = "corp",
          providerId   = "ldap",
          providerType = "org.keycloak.storage.UserStorageProvider",
          config       = Map("vendor" -> List("ad"))
        )
      ),
      (
        "PUT",
        "/admin/realms/shop/components/k1",
        "",
        """{"id":"k1","name":"corp","providerId":"ldap","providerType":"org.keycloak.storage.UserStorageProvider","config":{"vendor":["ad"]}}""",
        json
      )
    ),
    Route("delete a component", _.components.delete("k1"), ("DELETE", "/admin/realms/shop/components/k1", "", "", None)),
    Route(
      "read the types of the children of a component",
      _.components.subComponentTypes("k1", "org.keycloak.storage.ldap.mappers.LDAPStorageMapper"),
      (
        "GET",
        "/admin/realms/shop/components/k1/sub-component-types",
        "type=org.keycloak.storage.ldap.mappers.LDAPStorageMapper",
        "",
        None
      )
    ),
    Route(
      "synchronize all users of a federation",
      _.userStorage.sync("l1"),
      ("POST", "/admin/realms/shop/user-storage/l1/sync", "action=triggerFullSync", "", None),
      "{}"
    ),
    Route(
      "synchronize changed users of a federation",
      _.userStorage.sync("l1", full = false),
      ("POST", "/admin/realms/shop/user-storage/l1/sync", "action=triggerChangedUsersSync", "", None),
      "{}"
    ),
    Route(
      "run a mapper towards the federation",
      _.userStorage.syncMapper("l1", "m1", toKeycloak = false),
      ("POST", "/admin/realms/shop/user-storage/l1/mappers/m1/sync", "direction=keycloakToFed", "", None),
      "{}"
    ),
    Route(
      "remove the imported users",
      _.userStorage.removeImportedUsers("l1"),
      ("POST", "/admin/realms/shop/user-storage/l1/remove-imported-users", "", "", None)
    ),
    Route(
      "unlink the imported users",
      _.userStorage.unlinkUsers("l1"),
      ("POST", "/admin/realms/shop/user-storage/l1/unlink-users", "", "", None)
    ),
    Route(
      "read the name of a federation",
      _.userStorage.name("l1"),
      ("GET", "/admin/realms/shop/user-storage/l1/name", "", "", None),
      """{"id":"l1","name":"corp"}"""
    ),
    Route(
      "test signing in to an LDAP server",
      _.userStorage.testLdap(LdapConnectionTest(
        LdapTestAction.Authentication,
        "ldaps://ldap.example.com",
        Some("cn=admin"),
        Some(Secret("pw")),
        useTruststoreSpi = Some(TruststoreUse.Always),
        authType         = Some(LdapAuthType.Simple)
      )),
      (
        "POST",
        "/admin/realms/shop/testLDAPConnection",
        "",
        List(
          """{"action":"testAuthentication","connectionUrl":"ldaps://ldap.example.com","bindDn":"cn=admin",""",
          """"bindCredential":"pw","useTruststoreSpi":"always","authType":"simple"}"""
        ).mkString,
        json
      )
    ),
    Route(
      "read the capabilities of an LDAP server",
      _.userStorage.ldapCapabilities(LdapConnectionTest(connectionUrl = "ldap://ldap.example.com")),
      (
        "POST",
        "/admin/realms/shop/ldap-server-capabilities",
        "",
        """{"action":"testConnection","connectionUrl":"ldap://ldap.example.com"}""",
        json
      ),
      """[{"oid":"1.3.6.1.4.1.4203.1.11.1","type":"EXTENSION"}]"""
    ),
    Route("read the user profile", _.userProfile.config, ("GET", "/admin/realms/shop/users/profile", "", "", None), "{}"),
    Route(
      "replace the user profile",
      _.userProfile.update(UserProfileConfig(unmanagedAttributePolicy = Some("ADMIN_EDIT"))),
      (
        "PUT",
        "/admin/realms/shop/users/profile",
        "",
        """{"attributes":[],"groups":[],"unmanagedAttributePolicy":"ADMIN_EDIT"}""",
        json
      ),
      "{}"
    ),
    Route(
      "read the user profile metadata",
      _.userProfile.metadata,
      ("GET", "/admin/realms/shop/users/profile/metadata", "", "", None),
      "{}"
    ),
    Route(
      "read the lockout of a user",
      _.attackDetection.status(user),
      ("GET", "/admin/realms/shop/attack-detection/brute-force/users/u1", "", "", None),
      "{}"
    ),
    Route(
      "clear the lockout of a user",
      _.attackDetection.clear(user),
      ("DELETE", "/admin/realms/shop/attack-detection/brute-force/users/u1", "", "", None)
    ),
    Route(
      "clear all lockouts",
      _.attackDetection.clearAll,
      ("DELETE", "/admin/realms/shop/attack-detection/brute-force/users", "", "", None)
    ),
    Route(
      "send a test e-mail",
      _.testSmtp(Map("host" -> "smtp.example.com", "from" -> "noreply@example.com")),
      ("POST", "/admin/realms/shop/testSMTPConnection", "", """{"host":"smtp.example.com","from":"noreply@example.com"}""", json)
    ),
    Route("read the server info", _.client.serverInfo, ("GET", "/admin/serverinfo", "", "", None), "{}"),
    Route(
      "read the settings of a resource server",
      authz(_).settings,
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server", "", "", None),
      "{}"
    ),
    Route(
      "change the settings of a resource server",
      authz(_).update(ResourceServer(policyEnforcementMode = PolicyEnforcementMode.Permissive)),
      (
        "PUT",
        "/admin/realms/shop/clients/c1/authz/resource-server",
        "",
        """{"allowRemoteResourceManagement":false,"policyEnforcementMode":"PERMISSIVE","decisionStrategy":"UNANIMOUS","resources":[],"policies":[],"scopes":[]}""",
        json
      )
    ),
    Route(
      "export the authorization settings",
      authz(_).exportSettings,
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/settings", "", "", None),
      "{}"
    ),
    Route(
      "import the authorization settings",
      authz(_).importSettings(ResourceServer()),
      (
        "POST",
        "/admin/realms/shop/clients/c1/authz/resource-server/import",
        "",
        """{"allowRemoteResourceManagement":false,"policyEnforcementMode":"ENFORCING","decisionStrategy":"UNANIMOUS","resources":[],"policies":[],"scopes":[]}""",
        json
      )
    ),
    Route(
      "list resources",
      authz(_).resources.list(ResourceQuery(name = Some("inv"), deep = Some(false)), Page.of(0, 5)),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/resource", "name=inv&deep=false&first=0&max=5", "", None)
    ),
    Route(
      "create a resource",
      authz(_).resources.create(invoice),
      (
        "POST",
        "/admin/realms/shop/clients/c1/authz/resource-server/resource",
        "",
        """{"name":"invoice","uris":[],"scopes":[{"name":"view"}],"ownerManagedAccess":false,"attributes":{}}""",
        json
      ),
      invoiceJson
    ),
    Route(
      "read a resource",
      authz(_).resources.get("r1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/resource/r1", "", "", None),
      invoiceJson
    ),
    Route(
      "find a resource by name",
      authz(_).resources.find("invoice"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/resource/search", "name=invoice", "", None),
      invoiceJson
    ),
    Route(
      "replace a resource",
      authz(_).resources.update("r1", invoice),
      (
        "PUT",
        "/admin/realms/shop/clients/c1/authz/resource-server/resource/r1",
        "",
        """{"name":"invoice","uris":[],"scopes":[{"name":"view"}],"ownerManagedAccess":false,"attributes":{},"_id":"r1"}""",
        json
      )
    ),
    Route(
      "delete a resource",
      authz(_).resources.delete("r1"),
      ("DELETE", "/admin/realms/shop/clients/c1/authz/resource-server/resource/r1", "", "", None)
    ),
    Route(
      "read the attributes of a resource",
      authz(_).resources.attributes("r1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/resource/r1/attributes", "", "", None),
      "{}"
    ),
    Route(
      "read the permissions of a resource",
      authz(_).resources.permissions("r1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/resource/r1/permissions", "", "", None)
    ),
    Route(
      "read the scopes of a resource",
      authz(_).resources.scopes("r1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/resource/r1/scopes", "", "", None)
    ),
    Route(
      "list scopes",
      authz(_).scopes.list(Some("vi"), Page.of(0, 5)),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/scope", "name=vi&first=0&max=5", "", None)
    ),
    Route(
      "create a scope",
      authz(_).scopes.create(AuthorizationScope(name = "view")),
      ("POST", "/admin/realms/shop/clients/c1/authz/resource-server/scope", "", """{"name":"view"}""", json),
      scopeJson
    ),
    Route(
      "read a scope",
      authz(_).scopes.get("s1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/scope/s1", "", "", None),
      scopeJson
    ),
    Route(
      "find a scope by name",
      authz(_).scopes.find("view"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/scope/search", "name=view", "", None),
      scopeJson
    ),
    Route(
      "replace a scope",
      authz(_).scopes.update("s1", AuthorizationScope(name = "view", displayName = Some("View"))),
      (
        "PUT",
        "/admin/realms/shop/clients/c1/authz/resource-server/scope/s1",
        "",
        """{"id":"s1","name":"view","displayName":"View"}""",
        json
      )
    ),
    Route(
      "delete a scope",
      authz(_).scopes.delete("s1"),
      ("DELETE", "/admin/realms/shop/clients/c1/authz/resource-server/scope/s1", "", "", None)
    ),
    Route(
      "read the resources of a scope",
      authz(_).scopes.resources("s1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/scope/s1/resources", "", "", None)
    ),
    Route(
      "read the permissions of a scope",
      authz(_).scopes.permissions("s1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/scope/s1/permissions", "", "", None)
    ),
    Route(
      "list policies",
      authz(_).policies.list(
        PolicyQuery(name = Some("cl"), `type` = Some(PolicyType.Role), permission = Some(false)),
        Page.of(0, 10)
      ),
      (
        "GET",
        "/admin/realms/shop/clients/c1/authz/resource-server/policy",
        "name=cl&type=role&permission=false&first=0&max=10",
        "",
        None
      )
    ),
    Route(
      "find a policy by name",
      authz(_).policies.find("clerks"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/policy/search", "name=clerks", "", None),
      clerksSummary
    ),
    Route(
      "create a role policy",
      authz(_).policies.create(clerks),
      (
        "POST",
        "/admin/realms/shop/clients/c1/authz/resource-server/policy/role",
        "",
        """{"name":"clerks","logic":"POSITIVE","decisionStrategy":"UNANIMOUS","roles":[{"id":"clerk","required":true}],"type":"role"}""",
        json
      ),
      clerksJson
    ),
    Route(
      "read a policy as lists show it",
      authz(_).policies.summary("p1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/policy/p1", "", "", None),
      clerksSummary
    ),
    Route(
      "replace a role policy",
      authz(_).policies.update("p1", clerks),
      (
        "PUT",
        "/admin/realms/shop/clients/c1/authz/resource-server/policy/role/p1",
        "",
        """{"name":"clerks","id":"p1","logic":"POSITIVE","decisionStrategy":"UNANIMOUS","roles":[{"id":"clerk","required":true}],"type":"role"}""",
        json
      )
    ),
    Route(
      "delete a policy",
      authz(_).policies.delete("p1"),
      ("DELETE", "/admin/realms/shop/clients/c1/authz/resource-server/policy/p1", "", "", None)
    ),
    Route(
      "read the policies of an aggregate policy",
      authz(_).policies.associatedPolicies("p1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/policy/p1/associatedPolicies", "", "", None)
    ),
    Route(
      "read the policies that depend on a policy",
      authz(_).policies.dependentPolicies("p1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/policy/p1/dependentPolicies", "", "", None)
    ),
    Route(
      "read the types of policies",
      authz(_).policies.providers,
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/policy/providers", "", "", None)
    ),
    Route(
      "evaluate the policies",
      authz(_).policies.evaluate(PolicyEvaluation(userId = Some("u1"), resources = List(EvaluatedResource("r1", List("view"))))),
      (
        "POST",
        "/admin/realms/shop/clients/c1/authz/resource-server/policy/evaluate",
        "",
        """{"userId":"u1","roleIds":[],"resources":[{"_id":"r1","scopes":[{"name":"view"}]}],"context":{"attributes":{}},"entitlements":false}""",
        json
      ),
      """{"status":"PERMIT"}"""
    ),
    Route(
      "create a scope permission",
      authz(_).permissions.create(viewInvoices),
      (
        "POST",
        "/admin/realms/shop/clients/c1/authz/resource-server/permission/scope",
        "",
        """{"name":"view invoices","logic":"POSITIVE","decisionStrategy":"AFFIRMATIVE","resources":["invoice"],"scopes":["view"],"policies":["clerks"],"type":"scope"}""",
        json
      ),
      viewInvoicesJson
    ),
    Route(
      "list permissions",
      authz(_).permissions.list(PolicyQuery(resource = Some("r1"))),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/permission", "resource=r1", "", None)
    ),
    Route(
      "read the resources of a permission",
      authz(_).permissions.resources("x1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/permission/x1/resources", "", "", None)
    ),
    Route(
      "read the scopes of a permission",
      authz(_).permissions.scopes("x1"),
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/permission/x1/scopes", "", "", None)
    ),
    Route(
      "read the types of permissions",
      authz(_).permissions.providers,
      ("GET", "/admin/realms/shop/clients/c1/authz/resource-server/permission/providers", "", "", None)
    ),
    Route(
      "list organizations",
      _.organizations.list(
        OrganizationQuery(search = Some("ac"), attributes = Map("tier" -> "gold")),
        Page.of(0, 5),
        brief = false
      ),
      ("GET", "/admin/realms/shop/organizations", "search=ac&q=tier%3Agold&first=0&max=5&briefRepresentation=false", "", None)
    ),
    Route(
      "count organizations",
      _.organizations.count(OrganizationQuery(identityProvider = Some("acme-sso"))),
      ("GET", "/admin/realms/shop/organizations/count", "identityProvider=acme-sso", "", None),
      "1"
    ),
    Route(
      "read an organization",
      _.organizations.get(acme),
      ("GET", "/admin/realms/shop/organizations/acme", "", "", None),
      acmeJson
    ),
    Route(
      "replace an organization",
      _.organizations.update(acme, Organization(acme, "Acme", description = Some("Haulier"))),
      (
        "PUT",
        "/admin/realms/shop/organizations/acme",
        "",
        """{"id":"acme","name":"Acme","enabled":true,"description":"Haulier","attributes":{},"domains":[]}""",
        json
      )
    ),
    Route(
      "delete an organization",
      _.organizations.delete(acme),
      ("DELETE", "/admin/realms/shop/organizations/acme", "", "", None)
    ),
    Route(
      "read the organizations of a user",
      _.organizations.ofMember(user, brief = false),
      ("GET", "/admin/realms/shop/organizations/members/u1/organizations", "briefRepresentation=false", "", None)
    ),
    Route(
      "list members",
      _.organizations.members(acme).list(
        MemberQuery(search = Some("ann"), membershipType = Some(MembershipType.Managed)),
        Page.of(0, 10)
      ),
      (
        "GET",
        "/admin/realms/shop/organizations/acme/members",
        "search=ann&membershipType=MANAGED&first=0&max=10&briefRepresentation=true",
        "",
        None
      )
    ),
    Route(
      "count members",
      _.organizations.members(acme).count,
      ("GET", "/admin/realms/shop/organizations/acme/members/count", "", "", None),
      "2"
    ),
    Route(
      "add a member",
      _.organizations.members(acme).add(user),
      ("POST", "/admin/realms/shop/organizations/acme/members", "", """"u1"""", json)
    ),
    Route(
      "read a member",
      _.organizations.members(acme).get(user),
      ("GET", "/admin/realms/shop/organizations/acme/members/u1", "", "", None),
      annJson
    ),
    Route(
      "remove a member",
      _.organizations.members(acme).remove(user),
      ("DELETE", "/admin/realms/shop/organizations/acme/members/u1", "", "", None)
    ),
    Route(
      "change the membership type",
      _.organizations.members(acme).changeType(user, MembershipType.Managed),
      ("PUT", "/admin/realms/shop/organizations/acme/members/u1/membership-type", "", """"MANAGED"""", json)
    ),
    Route(
      "read the groups of a member",
      _.organizations.members(acme).groups(user, Some("eng")),
      ("GET", "/admin/realms/shop/organizations/acme/members/u1/groups", "search=eng&briefRepresentation=true", "", None)
    ),
    Route(
      "read the organizations of a member",
      _.organizations.members(acme).organizations(user),
      ("GET", "/admin/realms/shop/organizations/acme/members/u1/organizations", "briefRepresentation=true", "", None)
    ),
    Route(
      "invite an existing user",
      _.organizations.members(acme).inviteExisting(user),
      (
        "POST",
        "/admin/realms/shop/organizations/acme/members/invite-existing-user",
        "",
        """id=u1""",
        Some("application/x-www-form-urlencoded")
      )
    ),
    Route(
      "invite a new user",
      _.organizations.members(acme).invite(NewInvitation("bob@acme.example", firstName = Some("Bob")), clientId = Some("shop-ui")),
      (
        "POST",
        "/admin/realms/shop/organizations/acme/members/invite-user",
        "client_id=shop-ui",
        """email=bob%40acme.example&firstName=Bob""",
        Some("application/x-www-form-urlencoded")
      )
    ),
    Route(
      "list invitations",
      _.organizations.invitations(acme).list(InvitationQuery(
        email  = Some("bob@acme.example"),
        status = Some(InvitationStatus.Expired)
      )),
      ("GET", "/admin/realms/shop/organizations/acme/invitations", "email=bob%40acme.example&status=EXPIRED", "", None)
    ),
    Route(
      "read an invitation",
      _.organizations.invitations(acme).get("i1"),
      ("GET", "/admin/realms/shop/organizations/acme/invitations/i1", "", "", None),
      invitationJson
    ),
    Route(
      "withdraw an invitation",
      _.organizations.invitations(acme).delete("i1"),
      ("DELETE", "/admin/realms/shop/organizations/acme/invitations/i1", "", "", None)
    ),
    Route(
      "resend an invitation",
      _.organizations.invitations(acme).resend("i1"),
      ("POST", "/admin/realms/shop/organizations/acme/invitations/i1/resend", "", "", None)
    ),
    Route(
      "list linked identity providers",
      _.organizations.identityProviders(acme).list,
      ("GET", "/admin/realms/shop/organizations/acme/identity-providers", "", "", None)
    ),
    Route(
      "link an identity provider",
      _.organizations.identityProviders(acme).add("acme-sso"),
      ("POST", "/admin/realms/shop/organizations/acme/identity-providers", "", """"acme-sso"""", json)
    ),
    Route(
      "read a linked identity provider",
      _.organizations.identityProviders(acme).get("acme-sso"),
      ("GET", "/admin/realms/shop/organizations/acme/identity-providers/acme-sso", "", "", None),
      """{"alias":"acme-sso","providerId":"oidc"}"""
    ),
    Route(
      "change the link of an identity provider",
      _.organizations.identityProviders(acme).update(
        "acme-sso",
        OrganizationLink(autoMembership = true, membershipType = Some(MembershipType.Managed))
      ),
      (
        "PUT",
        "/admin/realms/shop/organizations/acme/identity-providers/acme-sso",
        "",
        """{"autoMembership":true,"membershipType":"MANAGED"}""",
        json
      )
    ),
    Route(
      "unlink an identity provider",
      _.organizations.identityProviders(acme).remove("acme-sso"),
      ("DELETE", "/admin/realms/shop/organizations/acme/identity-providers/acme-sso", "", "", None)
    ),
    Route(
      "read the groups of a linked identity provider",
      _.organizations.identityProviders(acme).groups("acme-sso"),
      ("GET", "/admin/realms/shop/organizations/acme/identity-providers/acme-sso/groups", "", "", None)
    ),
    Route(
      "list organization groups",
      _.organizations.groups(acme).list(GroupQuery(search = Some("eng")), Page.of(0, 5)),
      ("GET", "/admin/realms/shop/organizations/acme/groups", "search=eng&first=0&max=5", "", None)
    ),
    Route(
      "read an organization group",
      _.organizations.groups(acme).get(engineering),
      ("GET", "/admin/realms/shop/organizations/acme/groups/g1", "", "", None),
      engineeringJson
    ),
    Route(
      "read an organization group by path",
      _.organizations.groups(acme).byPath("/engineering/backend"),
      ("GET", "/admin/realms/shop/organizations/acme/groups/group-by-path/engineering/backend", "", "", None),
      engineeringJson
    ),
    Route(
      "change an organization group",
      _.organizations.groups(acme).update(engineering, GroupChange(name = Some("eng"))),
      ("PUT", "/admin/realms/shop/organizations/acme/groups/g1", "", """{"name":"eng"}""", json)
    ),
    Route(
      "delete an organization group",
      _.organizations.groups(acme).delete(engineering),
      ("DELETE", "/admin/realms/shop/organizations/acme/groups/g1", "", "", None)
    ),
    Route(
      "list the subgroups of an organization group",
      _.organizations.groups(acme).children(engineering),
      ("GET", "/admin/realms/shop/organizations/acme/groups/g1/children", "", "", None)
    ),
    Route(
      "list the members of an organization group",
      _.organizations.groups(acme).members(engineering),
      ("GET", "/admin/realms/shop/organizations/acme/groups/g1/members", "briefRepresentation=true", "", None)
    ),
    Route(
      "add a member to an organization group",
      _.organizations.groups(acme).addMember(engineering, user),
      ("PUT", "/admin/realms/shop/organizations/acme/groups/g1/members/u1", "", "", None)
    ),
    Route(
      "remove a member from an organization group",
      _.organizations.groups(acme).removeMember(engineering, user),
      ("DELETE", "/admin/realms/shop/organizations/acme/groups/g1/members/u1", "", "", None)
    ),
    Route(
      "read the realm roles of an organization group",
      _.organizations.groups(acme).roles(engineering).realmRoles,
      ("GET", "/admin/realms/shop/organizations/acme/groups/g1/role-mappings/realm", "", "", None)
    ),
    Route(
      "move a credential to the top",
      _.users.moveCredentialToFirst(user, "cr1"),
      ("POST", "/admin/realms/shop/users/u1/credentials/cr1/moveToFirst", "", "", None)
    ),
    Route(
      "move a credential after another",
      _.users.moveCredentialAfter(user, "cr2", "cr1"),
      ("POST", "/admin/realms/shop/users/u1/credentials/cr2/moveAfter/cr1", "", "", None)
    ),
    Route(
      "disable credential types",
      _.users.disableCredentialTypes(user, List(CredentialType.Password)),
      ("PUT", "/admin/realms/shop/users/u1/disable-credential-types", "", """["password"]""", json)
    ),
    Route(
      "read the credential types of the federation",
      _.users.storageCredentialTypes(user),
      ("GET", "/admin/realms/shop/users/u1/configured-user-storage-credential-types", "", "", None)
    ),
    Route(
      "read the consents of a user",
      _.users.consents(user),
      ("GET", "/admin/realms/shop/users/u1/consents", "", "", None)
    ),
    Route(
      "revoke a consent",
      _.users.revokeConsent(user, "shop-ui"),
      ("DELETE", "/admin/realms/shop/users/u1/consents/shop-ui", "", "", None)
    ),
    Route(
      "read the offline sessions of a user at a client",
      _.users.offlineSessions(user, c1),
      ("GET", "/admin/realms/shop/users/u1/offline-sessions/c1", "", "", None)
    ),
    Route(
      "impersonate a user",
      _.users.impersonate(user),
      ("POST", "/admin/realms/shop/users/u1/impersonation", "", "", None),
      """{"redirect":"https://login.example/realms/shop/account","sameRealm":false}"""
    ),
    Route(
      "read the unmanaged attributes of a user",
      _.users.unmanagedAttributes(user),
      ("GET", "/admin/realms/shop/users/u1/unmanagedAttributes", "", "", None),
      "{}"
    ),
    Route(
      "count the groups of a user",
      _.users.groupCount(user, Some("park")),
      ("GET", "/admin/realms/shop/users/u1/groups/count", "search=park", "", None),
      """{"count":2}"""
    ),
    Route(
      "end a session",
      _.deleteSession("s1"),
      ("DELETE", "/admin/realms/shop/sessions/s1", "isOffline=false", "", None)
    ),
    Route(
      "end an offline session",
      _.deleteSession("s1", offline = true),
      ("DELETE", "/admin/realms/shop/sessions/s1", "isOffline=true", "", None)
    ),
    Route(
      "push the revocation of a realm",
      _.pushRevocation,
      ("POST", "/admin/realms/shop/push-revocation", "", "", None),
      "{}"
    ),
    Route(
      "read the session counts of clients",
      _.clientSessionStats,
      ("GET", "/admin/realms/shop/client-session-stats", "", "", None)
    ),
    Route(
      "read the credential registrators",
      _.credentialRegistrators,
      ("GET", "/admin/realms/shop/credential-registrators", "", "", None)
    ),
    Route(
      "read the client registration policy types",
      _.clientRegistrationPolicyProviders,
      ("GET", "/admin/realms/shop/client-registration-policy/providers", "", "", None)
    ),
    Route(
      "convert a client descriptor",
      _.convertClientDescription("""{"client_id":"tool"}"""),
      ("POST", "/admin/realms/shop/client-description-converter", "", """{"client_id":"tool"}""", Some("text/plain")),
      """{"clientId":"tool"}"""
    ),
    Route(
      "read the client types",
      _.clientTypes,
      ("GET", "/admin/realms/shop/client-types", "", "", None),
      "{}"
    ),
    Route(
      "replace the client types",
      _.updateClientTypes(ClientTypes(List(ClientType(
        "kiosk",
        "default",
        config = Map("standardFlowEnabled" -> Json.obj("value" -> Json.False))
      )))),
      (
        "PUT",
        "/admin/realms/shop/client-types",
        "",
        """{"client-types":[{"name":"kiosk","provider":"default","config":{"standardFlowEnabled":{"value":false}}}],"global-client-types":[]}""",
        json
      )
    ),
    Route(
      "export a part of a realm",
      _.partialExport(groupsAndRoles = true),
      ("POST", "/admin/realms/shop/partial-export", "exportClients=false&exportGroupsAndRoles=true", "", None),
      "{}"
    ),
    Route(
      "import a part of a realm",
      _.partialImport(
        Json.obj("groups" -> Json.arr(Json.obj("name" -> Json.fromString("north"), "path" -> Json.fromString("/north")))),
        ImportPolicy.Skip
      ),
      (
        "POST",
        "/admin/realms/shop/partialImport",
        "",
        """{"groups":[{"name":"north","path":"/north"}],"ifResourceExists":"SKIP"}""",
        json
      ),
      "{}"
    ),
    Route(
      "list the locales with texts",
      _.localization.locales,
      ("GET", "/admin/realms/shop/localization", "", "", None)
    ),
    Route(
      "read the texts of a locale",
      _.localization.texts("pl", fallback = true),
      ("GET", "/admin/realms/shop/localization/pl", "useRealmDefaultLocaleFallback=true", "", None),
      "{}"
    ),
    Route(
      "add texts to a locale",
      _.localization.addTexts("pl", Map("greeting" -> "Witaj")),
      ("POST", "/admin/realms/shop/localization/pl", "", """{"greeting":"Witaj"}""", json)
    ),
    Route(
      "delete the texts of a locale",
      _.localization.deleteLocale("pl"),
      ("DELETE", "/admin/realms/shop/localization/pl", "", "", None)
    ),
    Route(
      "read a text",
      _.localization.text("pl", "greeting"),
      ("GET", "/admin/realms/shop/localization/pl/greeting", "", "", None),
      "Witaj"
    ),
    Route(
      "set a text",
      _.localization.setText("pl", "greeting", "Witaj"),
      ("PUT", "/admin/realms/shop/localization/pl/greeting", "", """Witaj""", Some("text/plain"))
    ),
    Route(
      "delete a text",
      _.localization.deleteText("pl", "greeting"),
      ("DELETE", "/admin/realms/shop/localization/pl/greeting", "", "", None)
    ),
    Route(
      "read the client policies",
      _.clientPolicies.policies(includeGlobal = true),
      ("GET", "/admin/realms/shop/client-policies/policies", "include-global-policies=true", "", None),
      "{}"
    ),
    Route(
      "replace the client policies",
      _.clientPolicies.updatePolicies(ClientPolicies(List(ClientPolicy("public-pkce", profiles = List("strict"))))),
      (
        "PUT",
        "/admin/realms/shop/client-policies/policies",
        "",
        """{"policies":[{"name":"public-pkce","enabled":true,"conditions":[],"profiles":["strict"]}],"globalPolicies":[]}""",
        json
      )
    ),
    Route(
      "read the client profiles",
      _.clientPolicies.profiles(),
      ("GET", "/admin/realms/shop/client-policies/profiles", "", "", None),
      "{}"
    ),
    Route(
      "replace the client profiles",
      _.clientPolicies.updateProfiles(ClientProfiles(List(ClientProfile(
        "strict",
        executors = List(ClientPolicyExecutor("pkce-enforcer", Map("auto-configure" -> Json.True)))
      )))),
      (
        "PUT",
        "/admin/realms/shop/client-policies/profiles",
        "",
        """{"profiles":[{"name":"strict","executors":[{"executor":"pkce-enforcer","configuration":{"auto-configure":true}}]}],"globalProfiles":[]}""",
        json
      )
    ),
    Route(
      "download a key store",
      _.clients.downloadKeyStore(c1, "jwt.credential", KeyStoreSettings(KeyStoreFormat.Pkcs12, "svc", Secret("k"), Secret("s"))),
      (
        "POST",
        "/admin/realms/shop/clients/c1/certificates/jwt.credential/download",
        "",
        """{"format":"PKCS12","keyAlias":"svc","keyPassword":"k","storePassword":"s","realmCertificate":false}""",
        json
      )
    ),
    Route(
      "generate a key store",
      _.clients.generateKeyStore(
        c1,
        "jwt.credential",
        KeyStoreSettings(KeyStoreFormat.Jks, "svc", Secret("k"), Secret("s"), keySize = Some(2048))
      ),
      (
        "POST",
        "/admin/realms/shop/clients/c1/certificates/jwt.credential/generate-and-download",
        "",
        """{"format":"JKS","keyAlias":"svc","keyPassword":"k","storePassword":"s","realmCertificate":false,"keySize":2048}""",
        json
      )
    ),
    Route(
      "read an example ID token",
      _.clients.exampleIdToken(c1, "u1"),
      ("GET", "/admin/realms/shop/clients/c1/evaluate-scopes/generate-example-id-token", "userId=u1&scope=openid", "", None),
      "{}"
    ),
    Route(
      "read an example userinfo",
      _.clients.exampleUserInfo(c1, "u1", "openid email"),
      (
        "GET",
        "/admin/realms/shop/clients/c1/evaluate-scopes/generate-example-userinfo",
        "userId=u1&scope=openid%20email",
        "",
        None
      ),
      "{}"
    ),
    Route(
      "read an example SAML response",
      _.clients.exampleSamlResponse(c1, "u1"),
      ("GET", "/admin/realms/shop/clients/c1/evaluate-scopes/generate-example-saml-response", "userId=u1&scope=openid", "", None),
      "\"<samlp:Response/>\""
    ),
    Route(
      "read the granted roles of a client scope",
      _.clients.grantedRoles(c1, "shop"),
      ("GET", "/admin/realms/shop/clients/c1/evaluate-scopes/scope-mappings/shop/granted", "", "", None)
    ),
    Route(
      "read the roles kept out of a client scope",
      _.clients.notGrantedRoles(c1, "shop"),
      ("GET", "/admin/realms/shop/clients/c1/evaluate-scopes/scope-mappings/shop/not-granted", "", "", None)
    ),
    Route(
      "read the adapter configuration",
      _.clients.installation(c1, "keycloak-oidc-keycloak-json"),
      ("GET", "/admin/realms/shop/clients/c1/installation/providers/keycloak-oidc-keycloak-json", "", "", None),
      "{}"
    ),
    Route(
      "register a node",
      _.clients.registerNode(c1, "10.0.0.5"),
      ("POST", "/admin/realms/shop/clients/c1/nodes", "", """{"node":"10.0.0.5"}""", json)
    ),
    Route(
      "unregister a node",
      _.clients.unregisterNode(c1, "10.0.0.5"),
      ("DELETE", "/admin/realms/shop/clients/c1/nodes/10.0.0.5", "", "", None)
    ),
    Route(
      "test the nodes",
      _.clients.testNodes(c1),
      ("GET", "/admin/realms/shop/clients/c1/test-nodes-available", "", "", None),
      "{}"
    ),
    Route(
      "regenerate a registration access token",
      _.clients.regenerateRegistrationToken(c1),
      ("POST", "/admin/realms/shop/clients/c1/registration-access-token", "", "", None),
      """{"id":"c1","clientId":"orders"}"""
    ),
    Route(
      "e-mail a password reset",
      _.users.resetPasswordEmail(user, Some("shop-ui")),
      ("PUT", "/admin/realms/shop/users/u1/reset-password-email", "client_id=shop-ui", "", None)
    ),
    Route(
      "search workflows",
      _.workflows.list(Some("dormant"), exact = true, Page(Some(0), Some(10))),
      ("GET", "/admin/realms/shop/workflows", "search=dormant&exact=true&first=0&max=10", "", None)
    ),
    Route(
      "read a workflow",
      _.workflows.get(WorkflowId("w1")),
      ("GET", "/admin/realms/shop/workflows/w1", "includeId=true", "", None),
      """{"name":"disable-dormant"}"""
    ),
    Route(
      "replace a workflow",
      _.workflows.update(WorkflowId("w1"), Workflow("disable-dormant", enabled = Some(false))),
      (
        "PUT",
        "/admin/realms/shop/workflows/w1",
        "",
        """{"name":"disable-dormant","steps":[],"enabled":false,"id":"w1","with":{}}""",
        json
      )
    ),
    Route(
      "delete a workflow",
      _.workflows.delete(WorkflowId("w1")),
      ("DELETE", "/admin/realms/shop/workflows/w1", "", "", None)
    ),
    Route(
      "activate a workflow for a user",
      _.workflows.activate(WorkflowId("w1"), user, Some("10d")),
      ("POST", "/admin/realms/shop/workflows/w1/activate/USERS/u1", "notBefore=10d", "", None)
    ),
    Route(
      "deactivate a workflow for a user",
      _.workflows.deactivate(WorkflowId("w1"), user),
      ("POST", "/admin/realms/shop/workflows/w1/deactivate/USERS/u1", "", "", None)
    ),
    Route(
      "read the workflows scheduled for a user",
      _.workflows.scheduled(user),
      ("GET", "/admin/realms/shop/workflows/scheduled/u1", "", "", None)
    ),
    Route(
      "migrate the resources of a step",
      _.workflows.migrate("s1", "s2"),
      ("POST", "/admin/realms/shop/workflows/migrate", "from=s1&to=s2", "", None)
    )
  )

  private def authz(realm: RealmApi): AuthorizationApi = realm.clients.authorization(c1)

  routes.foreach { route =>
    test(s"${route.name}: ${route.expected._1} ${route.expected._2}") {
      FakeKeycloak.of {
        case call if call.method == "GET" || route.answer != "[]" => FakeKeycloak.json(Status.Ok, route.answer)
        case _                                                    => FakeKeycloak.noContent
      }.flatMap(keycloak => keycloak.admin.flatMap(admin => route.call(admin.realm("shop")).value).product(keycloak.adminRequests))
        .map { (result, recorded) =>
          assert(result.isRight, result.toString)
          assertEquals(
            recorded.map(call => (call.method, call.path, call.query, call.body, call.contentType)),
            List(route.expected)
          )
        }
    }
  }

  test("reads several roles by name one call each and stops at the first missing one") {
    FakeKeycloak.of {
      case call if call.path.endsWith("/roles/clerk")   => FakeKeycloak.json(Status.Ok, role)
      case call if call.path.endsWith("/roles/manager") => FakeKeycloak.json(Status.NotFound, """{"error":"Could not find role"}""")
    }.flatMap(keycloak =>
      keycloak.admin.flatMap(_.realm("shop").roles.getAll(List(
        "clerk",
        "manager",
        "cashier"
      )).value).product(keycloak.adminRequests)
    )
      .map { (result, recorded) =>
        assertEquals(
          result.left.map(error => (error.code, error.arguments("problem"))),
          Left("coilix.keycloak.not.found" -> "Could not find role")
        )
        assertEquals(recorded.map(_.path.split('/').last), List("clerk", "manager"))
      }
  }

  test("fails the stream of users with the error of a page") {
    FakeKeycloak.of {
      case call if call.path.endsWith("/users") => FakeKeycloak.json(Status.Forbidden, """{"error":"unknown_error"}""")
    }
      .flatMap(_.admin.flatMap(_.realm("shop").users.stream().compile.toList.attempt))
      .map(result =>
        assertEquals(
          result.left.map { case failure: KeycloakException => failure.error.code; case other => other.toString },
          Left("coilix.keycloak.forbidden")
        )
      )
  }
}
