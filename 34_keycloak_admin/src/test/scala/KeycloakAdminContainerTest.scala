package dev.coilix.keycloak.admin

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import com.icegreen.greenmail.util.GreenMail
import com.icegreen.greenmail.util.ServerSetup
import dasniko.testcontainers.keycloak.KeycloakContainer
import dev.coilix.common.EitherIO
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.model.AdminResourceType
import dev.coilix.keycloak.admin.model.AuthenticationRequirement
import dev.coilix.keycloak.admin.model.AuthenticatorConfig
import dev.coilix.keycloak.admin.model.AuthorizationResource
import dev.coilix.keycloak.admin.model.AuthorizationScope
import dev.coilix.keycloak.admin.model.ClientChange
import dev.coilix.keycloak.admin.model.ClientPolicies
import dev.coilix.keycloak.admin.model.ClientPolicy
import dev.coilix.keycloak.admin.model.ClientPolicyCondition
import dev.coilix.keycloak.admin.model.ClientPolicyExecutor
import dev.coilix.keycloak.admin.model.ClientProfile
import dev.coilix.keycloak.admin.model.ClientProfiles
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.Component
import dev.coilix.keycloak.admin.model.CredentialType
import dev.coilix.keycloak.admin.model.DecisionEffect
import dev.coilix.keycloak.admin.model.DecisionStrategy
import dev.coilix.keycloak.admin.model.EvaluatedResource
import dev.coilix.keycloak.admin.model.EventType
import dev.coilix.keycloak.admin.model.EventsConfig
import dev.coilix.keycloak.admin.model.IdentityProvider
import dev.coilix.keycloak.admin.model.IdentityProviderMapper
import dev.coilix.keycloak.admin.model.ImportAction
import dev.coilix.keycloak.admin.model.ImportPolicy
import dev.coilix.keycloak.admin.model.InvitationStatus
import dev.coilix.keycloak.admin.model.KeyStoreFormat
import dev.coilix.keycloak.admin.model.KeyStoreSettings
import dev.coilix.keycloak.admin.model.KeyUpload
import dev.coilix.keycloak.admin.model.LdapConnectionTest
import dev.coilix.keycloak.admin.model.MembershipType
import dev.coilix.keycloak.admin.model.NewClient
import dev.coilix.keycloak.admin.model.NewClientScope
import dev.coilix.keycloak.admin.model.NewGroup
import dev.coilix.keycloak.admin.model.NewInitialAccessToken
import dev.coilix.keycloak.admin.model.NewInvitation
import dev.coilix.keycloak.admin.model.NewOrganization
import dev.coilix.keycloak.admin.model.NewRole
import dev.coilix.keycloak.admin.model.NewSubFlow
import dev.coilix.keycloak.admin.model.NewUser
import dev.coilix.keycloak.admin.model.OperationType
import dev.coilix.keycloak.admin.model.OrganizationDomain
import dev.coilix.keycloak.admin.model.OrganizationLink
import dev.coilix.keycloak.admin.model.PasswordCredential
import dev.coilix.keycloak.admin.model.Policy
import dev.coilix.keycloak.admin.model.PolicyEnforcementMode
import dev.coilix.keycloak.admin.model.PolicyEvaluation
import dev.coilix.keycloak.admin.model.PolicyRole
import dev.coilix.keycloak.admin.model.PolicyRule
import dev.coilix.keycloak.admin.model.PolicyType
import dev.coilix.keycloak.admin.model.ProfileAttribute
import dev.coilix.keycloak.admin.model.ProfilePermissions
import dev.coilix.keycloak.admin.model.ProtocolMapper
import dev.coilix.keycloak.admin.model.RealmChange
import dev.coilix.keycloak.admin.model.RequiredActionAlias
import dev.coilix.keycloak.admin.model.RequiredActionConfig
import dev.coilix.keycloak.admin.model.ResourceServer
import dev.coilix.keycloak.admin.model.StepStatus
import dev.coilix.keycloak.admin.model.UserChange
import dev.coilix.keycloak.admin.model.UserId
import dev.coilix.keycloak.admin.model.Workflow
import dev.coilix.keycloak.admin.model.WorkflowStep
import io.circe.Json
import munit.CatsEffectSuite
import org.keycloak.OAuth2Constants
import org.keycloak.admin.client.Keycloak
import org.keycloak.admin.client.KeycloakBuilder
import org.keycloak.representations.idm.ClientRepresentation
import org.keycloak.representations.idm.RealmRepresentation
import org.testcontainers.DockerClientFactory
import org.testcontainers.Testcontainers
import scala.concurrent.duration.Duration
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*
import scodec.bits.ByteVector

final class KeycloakAdminContainerTest extends CatsEffectSuite {

  override def munitIOTimeout: Duration = 5.minutes

  private val keycloak = ResourceSuiteLocalFixture(
    "keycloak",
    Resource.eval(IO.blocking(DockerClientFactory.instance.isDockerAvailable)).flatMap { available =>
      if (available) running.map(Some(_))
      else Resource.pure(None)
    }
  )

  private def running: Resource[IO, (KeycloakContainer, GreenMail)] =
    Resource.make(IO.blocking(KeycloakAdminContainerTest.mailServer()))(server => IO.blocking(server.stop())).flatMap { mail =>
      Resource
        .make(IO.blocking(KeycloakAdminContainerTest.started(mail.getSmtp.getPort)))(c => IO.blocking(c.stop()))
        .map(_ -> mail)
    }

  override def munitFixtures: Seq[munit.AnyFixture[?]] = List(keycloak)

  private def withShop[A](use: RealmApi => EitherIO[KeycloakError, A]): IO[Either[KeycloakError, A]] = {
    assume(keycloak().isDefined, "Docker is not available")
    val container = keycloak().fold(throw IllegalStateException("Docker is not available"))(_._1)
    val settings  = AdminClientSettings(
      container.getAuthServerUrl,
      username = Some(container.getAdminUsername),
      password = Some(Secret(container.getAdminPassword))
    )
    KeycloakAdminClients.resource(KeycloakAdminSettings(Map("main" -> settings))).use(clients =>
      use(clients.client("main").realm("shop")).value
    )
  }

  private def container: KeycloakContainer = keycloak().fold(throw IllegalStateException("Docker is not available"))(_._1)

  private def mail: GreenMail = keycloak().fold(throw IllegalStateException("Docker is not available"))(_._2)

  private def signIn(username: String, password: String): EitherIO[KeycloakError, String] =
    EitherIO.liftF(
      Resource
        .fromAutoCloseable(IO.blocking(Keycloak.getInstance(container.getAuthServerUrl, "shop", username, password, "shop-ui")))
        .use(client => IO.blocking(client.tokenManager.getAccessTokenString))
    )

  test("creates a realm with settings, reads its keys, records its events and deletes it") {
    withShop { shop =>
      val depot = shop.client.realm("depot")
      for {
        _       <- shop.client.realms.create(
                     "depot",
                     RealmChange(displayName = Some("Depot"), accessTokenLifespan = Some(600), registrationAllowed = Some(true))
                   )
        listed  <- shop.client.realms.list()
        created <- depot.get
        _       <- depot.update(RealmChange(displayName = Some("Main depot"), bruteForceProtected = Some(true)))
        changed <- depot.get
        keys    <- depot.keys
        _       <- depot.updateEventsConfig(EventsConfig(
                     eventsEnabled      = true,
                     eventsListeners    = List("jboss-logging"),
                     enabledEventTypes  = List("LOGIN"),
                     adminEventsEnabled = true
                   ))
        events  <- depot.eventsConfig
        _       <- depot.delete
        gone    <- EitherIO.liftF(depot.get.value)
      } yield {
        assert(listed.exists(_.realm == "depot"), listed.map(_.realm).toString)
        assertEquals(
          (created.displayName, created.accessTokenLifespan, created.registrationAllowed, created.enabled),
          (Some("Depot"), Some(600), Some(true), Some(true))
        )
        assertEquals(
          (changed.displayName, changed.bruteForceProtected, changed.accessTokenLifespan),
          (Some("Main depot"), Some(true), Some(600))
        )
        assert(keys.active.contains("RS256") && keys.keys.exists(key => keys.active.get("RS256").contains(key.kid)), keys.toString)
        assertEquals((events.eventsEnabled, events.enabledEventTypes, events.adminEventsEnabled), (true, List("LOGIN"), true))
        assertEquals(gone.left.map(_.code), Left("coilix.keycloak.not.found"))
      }
    }
  }

  test("builds a tree of groups, moves a group, and gives members the roles of their group") {
    withShop { shop =>
      val groups = shop.groups
      for {
        staff     <- groups.create(NewGroup("staff", Some("All staff"), Map("plant" -> List("7"))))
        parts     <- groups.createChild(staff, NewGroup("parts"))
        temp      <- groups.create(NewGroup("temp"))
        _         <- groups.move(temp, staff)
        byPath    <- groups.byPath("/staff/parts")
        children  <- groups.children(staff)
        found     <- groups.list(GroupQuery(search = Some("staff")))
        _         <- shop.roles.create(NewRole("stocker"))
        stocker   <- shop.roles.get("stocker")
        _         <- groups.roles(parts).grantRealm(List(stocker))
        id        <- shop.users.create(NewUser("hank"))
        _         <- shop.users.joinGroup(id, parts)
        members   <- groups.members(parts)
        effective <- shop.users.roles(id).effectiveRealmRoles()
        _         <- shop.addDefaultGroup(staff)
        defaults  <- shop.defaultGroups
        _         <- shop.removeDefaultGroup(staff)
        _         <- shop.users.delete(id)
        _         <- groups.delete(staff)
        gone      <- EitherIO.liftF(groups.get(parts).value)
      } yield {
        assertEquals(byPath.id, parts)
        assertEquals(children.map(_.name).sorted, List("parts", "temp"))
        assertEquals(found.headOption.map(group => (group.name, group.attributes)), Some(("staff", Map("plant" -> List("7")))))
        assertEquals(members.map(_.username), List("hank"))
        assert(effective.exists(_.name == "stocker"), effective.toString)
        assertEquals(defaults.map(_.path), List(Some("/staff")))
        assertEquals(gone.left.map(_.code), Left("coilix.keycloak.not.found"))
      }
    }
  }

  test("finds a sign-in among the user events and a created user among the admin events") {
    withShop { shop =>
      for {
        _      <-
          shop.updateEventsConfig(EventsConfig(eventsEnabled = true, enabledEventTypes = List("LOGIN"), adminEventsEnabled = true))
        id     <- shop.users.create(NewUser(
                    "ivy",
                    firstName   = Some("Ivy"),
                    lastName    = Some("Stone"),
                    email       = Some("ivy@example.com"),
                    credentials = List(PasswordCredential(Secret("Secret-123")))
                  ))
        _      <- signIn("ivy", "Secret-123")
        logins <- shop.events(EventQuery(types = List(EventType.Login), user = Some(id.value)))
        admin  <- shop.adminEvents(AdminEventQuery(
                    operationTypes = List(OperationType.Create),
                    resourceTypes  = List(AdminResourceType.User)
                  ))
        _      <- shop.users.delete(id)
      } yield {
        assertEquals(
          logins.map(event => (event.`type`, event.userId, event.clientId)),
          List((EventType.Login, Some(id), Some("shop-ui")))
        )
        assert(admin.exists(_.resourcePath.contains(s"users/${id.value}")), admin.toString)
      }
    }
  }

  private def clientToken(clientId: String, secret: String): EitherIO[KeycloakError, String] =
    EitherIO.liftF(
      Resource
        .fromAutoCloseable(
          IO.blocking(
            KeycloakBuilder
              .builder()
              .serverUrl(container.getAuthServerUrl)
              .realm("shop")
              .grantType(OAuth2Constants.CLIENT_CREDENTIALS)
              .clientId(clientId)
              .clientSecret(secret)
              .build()
          )
        )
        .use(client => IO.blocking(client.tokenManager.getAccessTokenString))
    )

  private def hardcoded(name: String, value: String): ProtocolMapper =
    ProtocolMapper(
      name           = name,
      protocolMapper = "oidc-hardcoded-claim-mapper",
      config         = Map("claim.name" -> name, "claim.value" -> value, "access.token.claim" -> "true", "jsonType.label" -> "String")
    )

  test("creates a confidential client, signs in with its regenerated secret and grants its service account a role") {
    withShop { shop =>
      val clients = shop.clients
      for {
        id        <- clients.create(NewClient(
                       "billing",
                       publicClient           = Some(false),
                       serviceAccountsEnabled = Some(true),
                       standardFlowEnabled    = Some(false),
                       attributes             = Some(Map("tier" -> "gold"))
                     ))
        found     <- clients.find("billing")
        _         <- clients.update(id, ClientChange(description = Some("Billing"), attributes = Some(Map("owner" -> "finance"))))
        changed   <- clients.get(id)
        first     <- clients.secret(id)
        fresh     <- clients.regenerateSecret(id)
        token     <- clientToken("billing", fresh.value.value)
        account   <- clients.serviceAccount(id)
        _         <- shop.roles.create(NewRole("biller"))
        biller    <- shop.roles.get("biller")
        _         <- shop.users.roles(account.id).grantRealm(List(biller))
        effective <- shop.users.roles(account.id).effectiveRealmRoles()
        _         <- clients.delete(id)
        gone      <- EitherIO.liftF(clients.get(id).value)
      } yield {
        assertEquals(found.map(_.id), Some(id))
        assertEquals((changed.description, changed.attributes.flatMap(_.get("owner"))), (Some("Billing"), Some("finance")))
        assert(first.value != fresh.value, "the secret did not change")
        assert(token.nonEmpty)
        assertEquals(account.username, "service-account-billing")
        assert(effective.exists(_.name == "biller"), effective.toString)
        assertEquals(gone.left.map(_.code), Left("coilix.keycloak.not.found"))
      }
    }
  }

  test("puts the claims of a client scope mapper and a client mapper into an example access token") {
    withShop { shop =>
      val clients = shop.clients
      for {
        scope     <- shop.clientScopes.create(NewClientScope("plant", protocolMappers = List(hardcoded("plant", "7"))))
        id        <- clients.create(NewClient("tracker", publicClient = Some(true)))
        _         <- clients.addDefaultScope(id, scope)
        defaults  <- clients.defaultScopes(id)
        mapper    <- clients.mappers(id).create(hardcoded("dock", "3"))
        _         <- clients.mappers(id).update(mapper, hardcoded("dock", "4"))
        mappers   <- clients.mappers(id).list
        evaluated <- clients.evaluateMappers(id)
        user      <- shop.users.create(NewUser("jack"))
        token     <- clients.exampleAccessToken(id, user.value)
        _         <- shop.users.delete(user)
        _         <- clients.delete(id)
        _         <- shop.clientScopes.delete(scope)
      } yield {
        assert(defaults.exists(_.name == "plant"), defaults.map(_.name).toString)
        assertEquals(mappers.map(m => (m.name, m.config.get("claim.value"))), List(("dock", Some("4"))))
        assert(Set("plant", "dock").subsetOf(evaluated.map(_.mapperName).toSet), evaluated.toString)
        assertEquals(
          (token.hcursor.get[String]("plant").toOption, token.hcursor.get[String]("dock").toOption),
          (Some("7"), Some("4"))
        )
      }
    }
  }

  test("limits the roles in the tokens of a client to its scope mappings, and issues registration tokens and keys") {
    withShop { shop =>
      val clients = shop.clients
      for {
        id      <- clients.create(NewClient("kiosk", publicClient = Some(true), fullScopeAllowed = Some(false)))
        _       <- shop.roles.create(NewRole("viewer"))
        viewer  <- shop.roles.get("viewer")
        _       <- clients.scopeMappings(id).grantRealm(List(viewer))
        mapped  <- clients.scopeMappings(id).realmRoles
        cert    <- clients.generateCertificate(id, "jwt.credential")
        created <- clients.createInitialAccessToken(NewInitialAccessToken(expiration = 600, count = 2))
        listed  <- clients.initialAccessTokens
        _       <- clients.deleteInitialAccessToken(created.id)
        after   <- clients.initialAccessTokens
        _       <- clients.delete(id)
      } yield {
        assertEquals(mapped.map(_.name), List("viewer"))
        assert(cert.certificate.isDefined && cert.privateKey.isDefined, cert.toString)
        assert(created.token.isDefined && listed.exists(_.id == created.id), listed.toString)
        assert(!after.exists(_.id == created.id), after.toString)
      }
    }
  }

  test("creates an identity provider with a mapper, reads its mapper types and deletes it") {
    withShop { shop =>
      val providers = shop.identityProviders
      val corp      = IdentityProvider(
        "corp",
        "oidc",
        displayName = Some("Corporate"),
        config      = Map(
          "clientId"         -> "shop",
          "clientSecret"     -> "corp-secret",
          "authorizationUrl" -> "https://corp.example.com/auth",
          "tokenUrl"         -> "https://corp.example.com/token",
          "clientAuthMethod" -> "client_secret_post"
        )
      )
      for {
        _       <- providers.create(corp)
        read    <- providers.get("corp")
        _       <- providers.update("corp", read.copy(trustEmail = true))
        changed <- providers.get("corp")
        types   <- providers.mapperTypes("corp")
        mapper  <- providers.createMapper(IdentityProviderMapper(
                     name                   = "dept",
                     identityProviderAlias  = "corp",
                     identityProviderMapper = "oidc-user-attribute-idp-mapper",
                     config                 = Map("claim" -> "dept", "user.attribute" -> "dept", "syncMode" -> "INHERIT")
                   ))
        mappers <- providers.mappers("corp")
        listed  <- providers.list(IdentityProviderQuery(search = Some("corp")))
        _       <- providers.deleteMapper("corp", mapper)
        _       <- providers.delete("corp")
        gone    <- EitherIO.liftF(providers.get("corp").value)
      } yield {
        assertEquals((read.displayName, read.config.get("clientSecret")), (Some("Corporate"), Some("**********")))
        assert(changed.trustEmail, changed.toString)
        assert(types.contains("oidc-user-attribute-idp-mapper"), types.keys.toString)
        assertEquals(mappers.map(m => (m.id, m.config.get("claim"))), List((Some(mapper), Some("dept"))))
        assertEquals(listed.map(_.alias), List("corp"))
        assertEquals(gone.left.map(_.code), Left("coilix.keycloak.not.found"))
      }
    }
  }

  test("copies the browser flow, adds and configures an OTP execution, and orders it") {
    withShop { shop =>
      val auth = shop.authentication
      for {
        _        <- auth.copyFlow("browser", "browser otp")
        otp      <- auth.addExecution("browser otp", "auth-otp-form")
        sub      <- auth.addSubFlow("browser otp", NewSubFlow("extra checks"))
        before   <- auth.executions("browser otp")
        added     = before.find(_.id == otp).fold(throw IllegalStateException("no OTP execution"))(identity)
        _        <- auth.updateExecution("browser otp", added.copy(requirement = Some(AuthenticationRequirement.Required)))
        _        <- auth.raiseExecution(otp)
        config   <-
          auth.configureExecution(otp, AuthenticatorConfig(alias = "otp-settings", config = Map("default.reference.value" -> "x")))
        stored   <- auth.config(config)
        after    <- auth.executions("browser otp")
        flows    <- auth.flowList
        copied    = flows.find(_.alias == "browser otp").fold(throw IllegalStateException("no copied flow"))(identity)
        _        <- auth.deleteConfig(config)
        _        <- auth.deleteFlow(copied.id.getOrElse(""))
        provided <- auth.authenticatorProviders
      } yield {
        val moved = after.find(_.id == otp)
        assertEquals(moved.map(_.requirement), Some(Some(AuthenticationRequirement.Required)))
        assert(moved.exists(execution => execution.index < added.index), (added, moved).toString)
        assert(after.exists(execution => execution.flowId.contains(sub) && execution.authenticationFlow), after.toString)
        assertEquals((stored.alias, stored.config.get("default.reference.value")), ("otp-settings", Some("x")))
        assert(!copied.builtIn && flows.exists(flow => flow.alias == "browser" && flow.builtIn), flows.map(_.alias).toString)
        assert(provided.exists(_.id == "auth-otp-form"), provided.map(_.id).toString)
      }
    }
  }

  test("changes, orders and configures the required actions of a realm") {
    withShop { shop =>
      val actions = shop.requiredActions
      for {
        all        <- actions.list
        totp       <- actions.get(RequiredActionAlias.ConfigureTotp)
        _          <- actions.update(RequiredActionAlias.ConfigureTotp, totp.copy(defaultAction = true))
        changed    <- actions.get(RequiredActionAlias.ConfigureTotp)
        _          <- actions.lower(RequiredActionAlias.ConfigureTotp)
        lowered    <- actions.get(RequiredActionAlias.ConfigureTotp)
        _          <- actions.update(RequiredActionAlias.ConfigureTotp, changed.copy(defaultAction = false))
        described  <- actions.configDescription(RequiredActionAlias.UpdatePassword)
        _          <- actions.updateConfig(RequiredActionAlias.UpdatePassword, RequiredActionConfig(Map("max_auth_age" -> "120")))
        configured <- actions.config(RequiredActionAlias.UpdatePassword)
        _          <- actions.deleteConfig(RequiredActionAlias.UpdatePassword)
      } yield {
        assert(all.exists(_.alias == RequiredActionAlias.UpdatePassword), all.map(_.alias).toString)
        assert(changed.defaultAction, changed.toString)
        assert(lowered.priority.zip(totp.priority).forall((after, before) => after > before), (totp, lowered).toString)
        assert(described.properties.exists(_.name == "max_auth_age"), described.toString)
        assertEquals(configured.config.get("max_auth_age"), Some("120"))
      }
    }
  }

  test("reads the server info with its version, themes and password policy rules") {
    withShop(shop => shop.client.serverInfo).map { found =>
      val info = found.fold(error => fail(error.message), identity)
      assert(info.systemInfo.exists(_.version.startsWith("26.")), info.systemInfo.toString)
      assert(info.themes.get("login").exists(_.exists(_.name == "keycloak.v2")), info.themes.keys.toString)
      assert(info.passwordPolicies.exists(_.id == "length"), info.passwordPolicies.map(_.id).toString)
      assert(info.componentTypes.contains("org.keycloak.storage.UserStorageProvider"), info.componentTypes.keys.toString)
    }
  }

  test(
    "creates an LDAP federation as a component, lists its mapper types, refuses a test of an unreachable server and imports nobody from it"
  ) {
    withShop { shop =>
      val ldap = Component(
        name         = "corp-ldap",
        providerId   = "ldap",
        providerType = "org.keycloak.storage.UserStorageProvider",
        config       = Map(
          "connectionUrl"         -> List("ldap://127.0.0.1:1"),
          "usersDn"               -> List("ou=people,dc=example,dc=com"),
          "vendor"                -> List("other"),
          "editMode"              -> List("READ_ONLY"),
          "usernameLDAPAttribute" -> List("uid"),
          "rdnLDAPAttribute"      -> List("uid"),
          "uuidLDAPAttribute"     -> List("entryUUID"),
          "userObjectClasses"     -> List("inetOrgPerson"),
          "authType"              -> List("none"),
          "connectionTimeout"     -> List("500")
        )
      )
      for {
        id      <- shop.components.create(ldap)
        stored  <- shop.components.get(id)
        listed  <- shop.components.list(ComponentQuery(`type` = Some("org.keycloak.storage.UserStorageProvider")))
        types   <- shop.components.subComponentTypes(id, "org.keycloak.storage.ldap.mappers.LDAPStorageMapper")
        mappers <- shop.components.list(ComponentQuery(parent = Some(id)))
        name    <- shop.userStorage.name(id)
        tested  <- EitherIO.liftF(shop.userStorage.testLdap(LdapConnectionTest(
                     connectionUrl     = "ldap://127.0.0.1:1",
                     connectionTimeout = Some("500")
                   )).value)
        synced  <- EitherIO.liftF(shop.userStorage.sync(id).value)
        _       <- shop.components.delete(id)
      } yield {
        assertEquals((stored.name, stored.config.get("editMode")), ("corp-ldap", Some(List("READ_ONLY"))))
        assertEquals(listed.map(_.id), List(Some(id)))
        assert(types.exists(_.id == "user-attribute-ldap-mapper"), types.map(_.id).toString)
        assert(mappers.nonEmpty, "Keycloak creates the default mappers of an LDAP federation")
        assertEquals(name, "corp-ldap")
        assert(tested.isLeft, tested.toString)
        assertEquals(synced.map(result => (result.added, result.status)), Right((0, Some("0 imported users, 0 updated users"))))
      }
    }
  }

  test("adds an attribute to the user profile and finds it in the metadata") {
    withShop { shop =>
      val profile = shop.userProfile
      val plant   = ProfileAttribute(
        "plant",
        displayName = Some("Plant"),
        validations = Map("length" -> Map("max" -> io.circe.Json.fromInt(10))),
        permissions = Some(ProfilePermissions(view = List("admin", "user"), edit = List("admin")))
      )
      for {
        before   <- profile.config
        stored   <- profile.update(before.copy(attributes = before.attributes :+ plant))
        metadata <- profile.metadata
        _        <- profile.update(before)
        after    <- profile.config
      } yield {
        assert(before.attributes.exists(_.name == "email"), before.attributes.map(_.name).toString)
        assertEquals(
          stored.attributes.find(_.name == "plant").flatMap(_.permissions),
          Some(ProfilePermissions(List("admin", "user"), List("admin")))
        )
        assert(metadata.attributes.exists(_.name == "plant"), metadata.attributes.map(_.name).toString)
        assert(!after.attributes.exists(_.name == "plant"), after.attributes.map(_.name).toString)
      }
    }
  }

  test("counts failed sign-ins of a user when brute force detection is on, and clears them") {
    withShop { shop =>
      for {
        _       <- shop.update(RealmChange(bruteForceProtected = Some(true), failureFactor = Some(30)))
        id      <- shop.users.create(NewUser(
                     "kate",
                     firstName   = Some("Kate"),
                     lastName    = Some("Lane"),
                     email       = Some("kate@example.com"),
                     credentials = List(PasswordCredential(Secret("Secret-123")))
                   ))
        _       <- EitherIO.liftF(signIn("kate", "wrong-1").value.attempt)
        _       <- EitherIO.liftF(signIn("kate", "wrong-2").value.attempt)
        counted <- shop.attackDetection.status(id)
        _       <- shop.attackDetection.clear(id)
        cleared <- shop.attackDetection.status(id)
        _       <- shop.attackDetection.clearAll
        _       <- shop.users.delete(id)
        _       <- shop.update(RealmChange(bruteForceProtected = Some(false)))
      } yield {
        assert(counted.numFailures >= 2, counted.toString)
        assertEquals(cleared.numFailures, 0)
      }
    }
  }

  private def authorizedClient(shop: RealmApi, clientId: String): EitherIO[KeycloakError, AuthorizationApi] =
    shop.clients
      .create(NewClient(
        clientId,
        publicClient                 = Some(false),
        serviceAccountsEnabled       = Some(true),
        authorizationServicesEnabled = Some(true)
      ))
      .map(shop.clients.authorization(_))

  private def evaluated(authorization: AuthorizationApi, user: UserId, resource: String): EitherIO[KeycloakError, DecisionEffect] =
    authorization.policies
      .evaluate(PolicyEvaluation(userId = Some(user.value), resources = List(EvaluatedResource(resource, List("view")))))
      .map(_.status)

  test("protects invoices with a scope permission for clerks in office hours and evaluates it for two users") {
    withShop { shop =>
      for {
        authorization <- authorizedClient(shop, "invoices")
        _             <- authorization.update(ResourceServer(policyEnforcementMode = PolicyEnforcementMode.Permissive))
        settings      <- authorization.settings
        view          <- authorization.scopes.create(AuthorizationScope(name = "view"))
        _             <- authorization.scopes.create(AuthorizationScope(name = "edit"))
        invoice       <- authorization.resources.create(AuthorizationResource(
                           name   = "invoice",
                           `type` = Some("urn:invoices:invoice"),
                           uris   = List("/invoices/*"),
                           scopes = List(AuthorizationScope(name = "view"), AuthorizationScope(name = "edit"))
                         ))
        found         <- authorization.resources.find("invoice")
        _             <- shop.roles.create(NewRole("clerk"))
        clerkRole     <- shop.roles.get("clerk")
        clerks        <- authorization.policies.create(Policy("clerks", PolicyRule.Role(List(PolicyRole("clerk", required = true)))))
        hours         <- authorization.policies.create(Policy("all day", PolicyRule.Time(hour = Some("0"), hourEnd = Some("23"))))
        both          <- authorization.policies.create(Policy(
                           "clerks all day",
                           PolicyRule.Aggregate(List("clerks", "all day")),
                           decisionStrategy = DecisionStrategy.Unanimous
                         ))
        permission    <- authorization.permissions.create(Policy(
                           "view invoices",
                           PolicyRule.ScopePermission(List("invoice"), List("view"), policies = List("clerks all day")),
                           decisionStrategy = DecisionStrategy.Affirmative
                         ))
        readRole      <- authorization.policies.get(clerks.id.getOrElse(""))
        readBoth      <- authorization.policies.get(both.id.getOrElse(""))
        readView      <- authorization.permissions.get(permission.id.getOrElse(""))
        dependents    <- authorization.policies.dependentPolicies(clerks.id.getOrElse(""))
        onInvoice     <- authorization.resources.permissions(invoice.id.getOrElse(""))
        clara         <- shop.users.create(NewUser("clara"))
        _             <- shop.users.roles(clara).grantRealm(List(clerkRole))
        dave          <- shop.users.create(NewUser("dave"))
        forClara      <- evaluated(authorization, clara, invoice.id.getOrElse(""))
        forDave       <- evaluated(authorization, dave, invoice.id.getOrElse(""))
        _             <- authorization.policies.update(clerks.id.getOrElse(""), readRole.copy(description = Some("Clerks")))
        changed       <- authorization.policies.summary(clerks.id.getOrElse(""))
        types         <- authorization.policies.providers
        _             <- authorization.permissions.delete(permission.id.getOrElse(""))
        gone          <- authorization.permissions.find("view invoices")
      } yield {
        assertEquals(settings.policyEnforcementMode, PolicyEnforcementMode.Permissive)
        assertEquals(found.flatMap(_.id), invoice.id)
        assertEquals(invoice.scopes.map(_.name).sorted, List("edit", "view"))
        assertEquals(readRole.rule, PolicyRule.Role(List(PolicyRole(clerkRole.id.value, required = true))))
        assertEquals(
          readBoth.rule match { case PolicyRule.Aggregate(ids) => ids.toSet; case _ => Set.empty },
          List(clerks, hours).flatMap(_.id).toSet
        )
        assertEquals(
          (readView.decisionStrategy, readView.rule),
          (DecisionStrategy.Affirmative, PolicyRule.ScopePermission(invoice.id.toList, view.id.toList, None, both.id.toList))
        )
        assertEquals(dependents.map(_.name), List("clerks all day"))
        assertEquals(onInvoice.map(_.name), List("view invoices"))
        assertEquals((forClara, forDave), (DecisionEffect.Permit, DecisionEffect.Deny))
        assertEquals(changed.description, Some("Clerks"))
        assertEquals(
          List(PolicyType.Role, PolicyType.Time, PolicyType.Aggregate, PolicyType.Regex).filterNot(kind =>
            types.exists(_.`type` == kind)
          ),
          Nil
        )
        assertEquals(gone, None)
      }
    }
  }

  test("exports the authorization settings of a client and imports them into another") {
    withShop { shop =>
      for {
        source   <- authorizedClient(shop, "ledger")
        _        <- source.resources.create(AuthorizationResource(name = "entry", scopes = List(AuthorizationScope(name = "post"))))
        _        <- source.policies.create(Policy("plant claim", PolicyRule.Regex("plant", "^north$")))
        _        <- source.permissions.create(Policy(
                      "all entries",
                      PolicyRule.ResourcePermission(List("entry"), policies = List("plant claim"))
                    ))
        exported <- source.exportSettings
        target   <- authorizedClient(shop, "ledger-copy")
        _        <- target.importSettings(exported)
        copied   <- target.resources.list(ResourceQuery(name = Some("entry"), exactName = Some(true)))
        rules    <- target.policies.list(PolicyQuery(permission = Some(false)))
        regex    <- target.policies.get(rules.find(_.name == "plant claim").flatMap(_.id).getOrElse(""))
        granted  <- target.permissions.list()
      } yield {
        assertEquals(exported.resources.map(_.name), List("entry"))
        assertEquals(copied.map(_.name), List("entry"))
        assertEquals(regex.rule, PolicyRule.Regex("plant", "^north$"))
        assertEquals(granted.map(_.name), List("all entries"))
      }
    }
  }

  private def received(recipient: String): EitherIO[KeycloakError, List[String]] = EitherIO.liftF(waitForMail(recipient, 50))

  private def waitForMail(recipient: String, attempts: Int): IO[List[String]] =
    IO.blocking(subjectsTo(recipient)).flatMap { found =>
      if (found.nonEmpty || attempts <= 0) IO.pure(found) else IO.sleep(200.millis) *> waitForMail(recipient, attempts - 1)
    }

  private def subjectsTo(recipient: String): List[String] =
    mail.getReceivedMessages.toList.filter(_.getAllRecipients.exists(_.toString == recipient)).map(_.getSubject)

  test("creates an organization with a member, a linked identity provider and groups, and changes them") {
    withShop { shop =>
      val organizations = shop.organizations
      val sso           = IdentityProvider(
        "acme-sso",
        "oidc",
        config = Map(
          "clientId"         -> "shop",
          "clientSecret"     -> "acme-secret",
          "authorizationUrl" -> "https://sso.acme.example/auth",
          "tokenUrl"         -> "https://sso.acme.example/token"
        )
      )
      for {
        acme      <- organizations.create(
                       NewOrganization("Acme", List(OrganizationDomain("acme.example")), attributes = Map("tier" -> List("gold")))
                     )
        read      <- organizations.get(acme)
        _         <- organizations.update(acme, read.copy(description = Some("Customer")))
        changed   <- organizations.get(acme)
        counted   <- organizations.count(OrganizationQuery(search = Some("Acme"), exact = Some(true)))
        ann       <- shop.users.create(NewUser("ann.acme", email = Some("ann@acme.example")))
        _         <- organizations.members(acme).add(ann)
        _         <- organizations.members(acme).changeType(ann, MembershipType.Managed)
        member    <- organizations.members(acme).get(ann)
        managed   <- organizations.members(acme).list(MemberQuery(membershipType = Some(MembershipType.Managed)))
        joined    <- organizations.ofMember(ann)
        _         <- shop.identityProviders.create(sso)
        _         <- organizations.identityProviders(acme).add("acme-sso")
        _         <- organizations.identityProviders(acme)
                       .update("acme-sso", OrganizationLink(autoMembership = true, membershipType = Some(MembershipType.Managed)))
        linked    <- organizations.identityProviders(acme).get("acme-sso")
        _         <- shop.roles.create(NewRole("acme-engineer"))
        engineer  <- shop.roles.get("acme-engineer")
        team      <- organizations.groups(acme).create(NewGroup("engineering"))
        backend   <- organizations.groups(acme).createChild(team, NewGroup("backend"))
        byPath    <- organizations.groups(acme).byPath("/engineering/backend")
        _         <- organizations.groups(acme).addMember(backend, ann)
        _         <- organizations.groups(acme).roles(backend).grantRealm(List(engineer))
        inGroup   <- organizations.groups(acme).members(backend)
        groupsOf  <- organizations.members(acme).groups(ann)
        roles     <- organizations.groups(acme).roles(backend).realmRoles
        realmWide <- shop.groups.list(GroupQuery(search = Some("engineering")))
        _         <- organizations.identityProviders(acme).remove("acme-sso")
        unlinked  <- organizations.identityProviders(acme).list
        _         <- organizations.delete(acme)
        gone      <- EitherIO.liftF(shop.users.get(ann).value)
      } yield {
        assertEquals((changed.description, changed.attributes), (Some("Customer"), Map("tier" -> List("gold"))))
        assertEquals(counted, 1L)
        assertEquals((member.membershipType, managed.map(_.id), joined.map(_.id)), (MembershipType.Managed, List(ann), List(acme)))
        assertEquals(
          linked.organizationLinks,
          List(OrganizationLink(Some(acme), autoMembership = true, membershipType = Some(MembershipType.Managed)))
        )
        assertEquals((byPath.id, inGroup.map(_.id), groupsOf.map(_.name)), (backend, List(ann), List("backend")))
        assertEquals((roles.map(_.name), realmWide), (List("acme-engineer"), Nil))
        assertEquals(unlinked, Nil)
        assertEquals(gone.left.map(_.code), Left("coilix.keycloak.not.found"))
      }
    }
  }

  test("invites a new and an existing user to an organization by e-mail and withdraws an invitation") {
    withShop { shop =>
      val organizations = shop.organizations
      for {
        globex     <- organizations.create(NewOrganization("Globex", List(OrganizationDomain("globex.example"))))
        _          <- organizations.members(globex).invite(NewInvitation("bob@globex.example", Some("Bob"), Some("Brown")))
        toBob      <- received("bob@globex.example")
        pending    <- organizations.invitations(globex).list(InvitationQuery(email = Some("bob@globex.example")))
        invitation <-
          EitherIO.fromOption(pending.headOption, KeycloakError.Rejected(AdminOperation(AdminMethod.Get, "invitations"), "none"))
        _          <- organizations.invitations(globex).resend(invitation.id)
        _          <- organizations.invitations(globex).delete(invitation.id)
        left       <- organizations.invitations(globex).list()
        carl       <- shop.users.create(NewUser("carl.globex", email = Some("carl@globex.example")))
        _          <- organizations.members(globex).inviteExisting(carl)
        toCarl     <- received("carl@globex.example")
        taken      <- EitherIO.liftF(organizations.create(NewOrganization("Globex", List(OrganizationDomain("globex.example")))).value)
        _          <- organizations.delete(globex)
      } yield {
        assert(toBob.nonEmpty, "no invitation e-mail to Bob")
        assertEquals(
          (invitation.firstName, invitation.lastName, invitation.status),
          (Some("Bob"), Some("Brown"), InvitationStatus.Pending)
        )
        assertEquals(left, Nil)
        assert(toCarl.nonEmpty, "no invitation e-mail to Carl")
        assertEquals(taken.left.map(_.code), Left("coilix.keycloak.conflict"))
      }
    }
  }

  test("overrides a text of the sign-in page for a locale, and enforces PKCE on public clients with a client policy") {
    withShop { shop =>
      val localization = shop.localization
      val policies     = shop.clientPolicies
      val profile      =
        ClientProfile("strict", executors = List(ClientPolicyExecutor("pkce-enforcer", Map("auto-configure" -> Json.True))))
      val policy       = ClientPolicy(
        "public-pkce",
        conditions = List(ClientPolicyCondition("client-access-type", Map("type" -> Json.arr(Json.fromString("public"))))),
        profiles   = List("strict")
      )
      for {
        _        <- localization.addTexts("pl", Map("loginTitle" -> "Zaloguj się", "doLogIn" -> "Wejdź"))
        _        <- localization.setText("pl", "doLogIn", "Zaloguj")
        changed  <- localization.text("pl", "doLogIn")
        _        <- localization.deleteText("pl", "loginTitle")
        texts    <- localization.texts("pl")
        locales  <- localization.locales
        _        <- localization.deleteLocale("pl")
        missing  <- EitherIO.liftF(localization.text("pl", "doLogIn").value)
        _        <- policies.updateProfiles(ClientProfiles(List(profile)))
        _        <- policies.updatePolicies(ClientPolicies(List(policy)))
        profiles <- policies.profiles(includeGlobal = true)
        read     <- policies.policies()
        _        <- policies.updatePolicies(ClientPolicies())
        _        <- policies.updateProfiles(ClientProfiles())
      } yield {
        assertEquals(changed, "Zaloguj")
        assertEquals(texts, Map("doLogIn" -> "Zaloguj"))
        assertEquals(locales, List("pl"))
        assertEquals(missing.left.map(_.code), Left("coilix.keycloak.not.found"))
        assertEquals(profiles.profiles.map(_.name), List("strict"))
        assert(profiles.globalProfiles.exists(_.name == "fapi-1-baseline"), "no global profiles")
        assertEquals(read.policies.map(found => (found.name, found.profiles)), List(("public-pkce", List("strict"))))
      }
    }
  }

  test("imports users and groups into a realm, skipping or refusing those that exist, and exports its groups") {
    withShop { shop =>
      val content = Json.obj(
        "users"  -> Json.arr(Json.obj("username" -> Json.fromString("imported.user"), "enabled" -> Json.True)),
        "groups" -> Json.arr(Json.obj("name" -> Json.fromString("imported"), "path" -> Json.fromString("/imported")))
      )
      for {
        added    <- shop.partialImport(content, ImportPolicy.Skip)
        skipped  <- shop.partialImport(content, ImportPolicy.Skip)
        refused  <- EitherIO.liftF(shop.partialImport(content, ImportPolicy.Fail).value)
        exported <- shop.partialExport(groupsAndRoles = true)
        found    <- shop.users.find("imported.user")
        group    <- shop.groups.byPath("imported")
        _        <- found.fold(EitherIO.right[KeycloakError, Unit](()))(user => shop.users.delete(user.id))
        _        <- shop.groups.delete(group.id)
      } yield {
        assertEquals((added.added, added.skipped), (2, 0))
        assertEquals(added.results.map(_.action).toSet, Set(ImportAction.Added))
        assertEquals((skipped.added, skipped.skipped), (0, 2))
        assertEquals(refused.left.map(_.code), Left("coilix.keycloak.conflict"))
        assert(exported.hcursor.downField("groups").values.exists(_.nonEmpty), "no groups in the export")
      }
    }
  }

  test("reads the sessions of a signed-in user by client, ends one, and changes the order and types of its credentials") {
    withShop { shop =>
      val users = shop.users
      for {
        id          <- users.create(NewUser(
                         "lena",
                         firstName   = Some("Lena"),
                         lastName    = Some("Hart"),
                         email       = Some("lena@example.com"),
                         credentials = List(PasswordCredential(Secret("Secret-123")))
                       ))
        _           <- signIn("lena", "Secret-123")
        stats       <- shop.clientSessionStats
        sessions    <- users.sessions(id)
        session     <-
          EitherIO.fromOption(sessions.headOption, KeycloakError.Rejected(AdminOperation(AdminMethod.Get, "sessions"), "none"))
        _           <- shop.deleteSession(session.id)
        left        <- users.sessions(id)
        credentials <- users.credentials(id)
        _           <- users.moveCredentialToFirst(id, credentials.head.id)
        consents    <- users.consents(id)
        groups      <- users.groupCount(id)
        unmanaged   <- users.unmanagedAttributes(id)
        storage     <- users.storageCredentialTypes(id)
        registrars  <- shop.credentialRegistrators
        converted   <- shop.convertClientDescription(
                         """{"client_name":"Tool","redirect_uris":["https://tool.example/callback"]}"""
                       )
        _           <- users.delete(id)
      } yield {
        assertEquals(stats.find(_.clientId == "shop-ui").map(_.active), Some(1L))
        assertEquals(left, Nil)
        assertEquals((consents, groups, unmanaged, storage), (Nil, 0L, Map.empty[String, List[String]], Nil))
        assert(registrars.contains(RequiredActionAlias.ConfigureTotp), s"no TOTP registrator in $registrars")
        assertEquals(converted.redirectUris, Some(List("https://tool.example/callback")))
      }
    }
  }

  private def aliases(store: ByteVector, password: String): List[String] = {
    val keys = java.security.KeyStore.getInstance("PKCS12")
    keys.load(java.io.ByteArrayInputStream(store.toArray), password.toCharArray)
    keys.aliases.asScala.toList
  }

  test("generates a key store of a client, uploads it back, and reads its adapter configuration, nodes and token scope") {
    withShop { shop =>
      val clients  = shop.clients
      val settings = KeyStoreSettings(KeyStoreFormat.Pkcs12, "keys", Secret("Store-123"), Secret("Store-123"))
      for {
        id        <- clients.create(NewClient("keys", publicClient = Some(false), serviceAccountsEnabled = Some(true)))
        generated <- clients.generateKeyStore(id, "jwt.credential", settings)
        uploaded  <-
          clients.uploadKey(
            id,
            "jwt.credential",
            KeyUpload(KeyStoreFormat.Pkcs12, generated, Some("keys"), Some(Secret("Store-123")), Some(Secret("Store-123")))
          )
        stored    <- clients.certificate(id, "jwt.credential")
        again     <- clients.downloadKeyStore(id, "jwt.credential", settings)
        adapter   <- clients.installation(id, "keycloak-oidc-keycloak-json")
        _         <- clients.registerNode(id, "10.0.0.5")
        nodes     <- clients.get(id)
        _         <- clients.unregisterNode(id, "10.0.0.5")
        tested    <- clients.testNodes(id)
        granted   <- clients.grantedRoles(id, "shop")
        withToken <- clients.regenerateRegistrationToken(id)
        _         <- clients.delete(id)
      } yield {
        assertEquals(aliases(generated, "Store-123"), List("keys"))
        assertEquals(uploaded.certificate, stored.certificate)
        assertEquals(aliases(again, "Store-123"), List("keys"))
        assert(adapter.contains("\"resource\" : \"keys\""), adapter)
        assertEquals(nodes.registeredNodes.map(_.keySet), Some(Set("10.0.0.5")))
        assertEquals(tested.failedRequests, Nil)
        assert(granted.exists(_.name == "offline_access"), s"no offline_access in $granted")
        assert(withToken.registrationAccessToken.isDefined, "no registration access token")
      }
    }
  }

  test("creates a workflow that disables dormant accounts, schedules it for a user and stops it") {
    withShop { shop =>
      val workflows = shop.workflows
      val dormant   = Workflow(
        "disable-dormant",
        on    = Some("user_created"),
        steps = List(
          WorkflowStep("notify-user", after  = Some("30d"), settings = Map("message" -> "Sign in to keep your account")),
          WorkflowStep("disable-user", after = Some("60d"))
        )
      )
      for {
        id        <- workflows.create(dormant)
        read      <- workflows.get(id)
        _         <- workflows.update(id, read.copy(steps = List(WorkflowStep("disable-user", after = Some("90d")))))
        found     <- workflows.list(Some("disable-dormant"), exact = true)
        user      <- shop.users.create(NewUser("otto"))
        _         <- workflows.activate(id, user)
        scheduled <- workflows.scheduled(user)
        _         <- workflows.deactivate(id, user)
        stopped   <- workflows.scheduled(user)
        refused   <-
          EitherIO.liftF(workflows.create(Workflow("broken", Some("user_created"), List(WorkflowStep("no-such-step")))).value)
        _         <- workflows.delete(id)
        missing   <- EitherIO.liftF(workflows.get(id).value)
        _         <- shop.users.delete(user)
      } yield {
        assertEquals(
          read.steps.map(step => (step.uses, step.after)),
          List(("notify-user", Some("30d")), ("disable-user", Some("60d")))
        )
        assertEquals(read.steps.head.settings, Map("message" -> "Sign in to keep your account"))
        assertEquals(found.map(_.id), List(Some(id)))
        assertEquals(
          scheduled.flatMap(_.steps.map(step => (step.uses, step.status))),
          List(("disable-user", Some(StepStatus.Pending)))
        )
        assert(scheduled.flatMap(_.steps).forall(_.scheduledAt.isDefined), s"no schedule in $scheduled")
        assertEquals(stopped, Nil)
        assertEquals(refused.left.map(_.code), Left("coilix.keycloak.invalid"))
        assertEquals(missing.left.map(_.code), Left("coilix.keycloak.not.found"))
      }
    }
  }

  test("creates, finds, changes, counts and deletes a user") {
    withShop { shop =>
      val users = shop.users
      for {
        id      <- users.create(NewUser(
                     "ann",
                     email       = Some("ann@example.com"),
                     firstName   = Some("Ann"),
                     lastName    = Some("Clerk"),
                     credentials = List(PasswordCredential(Secret("Secret-123")))
                   ))
        found   <- users.find("ann")
        _       <- users.update(id, UserChange(firstName = Some("Anna")))
        changed <- users.get(id, profileMetadata = true)
        count   <- users.count(UserQuery(search = Some("ann")))
        creds   <- users.credentials(id)
        _       <- users.delete(id)
        gone    <- EitherT.liftF(users.get(id).value)
      } yield {
        assertEquals(found.map(_.id), Some(id))
        assertEquals((changed.firstName, changed.email, changed.enabled), (Some("Anna"), Some("ann@example.com"), true))
        assert(changed.userProfileMetadata.exists(_.attributes.exists(_.name == "email")), changed.toString)
        assertEquals(count, 1)
        assertEquals(creds.map(_.`type`), List(CredentialType.Password))
        assertEquals(gone.left.map(_.code), Left("coilix.keycloak.not.found"))
      }
    }
  }

  test("reports a taken user name as a conflict and a refused e-mail with its field") {
    withShop { shop =>
      for {
        id        <- shop.users.create(NewUser("bob", email = Some("bob@example.com")))
        duplicate <- EitherT.liftF(shop.users.create(NewUser("bob")).value)
        invalid   <- EitherT.liftF(shop.users.create(NewUser("carl", email = Some("not-an-email"))).value)
        _         <- shop.users.delete(id)
      } yield {
        assertEquals(duplicate.left.map(_.code), Left("coilix.keycloak.conflict"))
        invalid match {
          case Left(KeycloakError.Invalid(_, problem)) =>
            assert(problem.fields.exists(_.field == "email") || problem.message.isDefined, problem.toString)
          case other                                   => fail(s"Expected Invalid, got $other")
        }
      }
    }
  }

  test("grants a composite realm role and a client role, and reads the effective roles") {
    withShop { shop =>
      val orders =
        ClientUuid(KeycloakAdminContainerTest.ordersUuid(container))
      for {
        _         <- shop.roles.create(NewRole("clerk", Some("Serves customers")))
        _         <- shop.roles.create(NewRole("manager"))
        clerk     <- shop.roles.get("clerk")
        _         <- shop.roles.addComposites("manager", List(clerk))
        manager   <- shop.roles.get("manager")
        _         <- shop.clientRoles(orders).create(NewRole("refund"))
        refund    <- shop.clientRoles(orders).get("refund")
        id        <- shop.users.create(NewUser("dora"))
        _         <- shop.users.roles(id).grantRealm(List(manager))
        _         <- shop.users.roles(id).grantClient(orders, List(refund))
        effective <- shop.users.roles(id).effectiveRealmRoles()
        mappings  <- shop.users.roles(id).all
        holders   <- shop.roles.users("manager")
        byId      <- shop.rolesById.get(clerk.id)
        _         <- shop.users.delete(id)
      } yield {
        assert(manager.composite, manager.toString)
        assert(effective.map(_.name).toSet.contains("clerk"), effective.toString)
        assertEquals(mappings.realmMappings.map(_.name).filter(Set("manager", "clerk")), List("manager"))
        assertEquals(mappings.clientMappings.get("orders").map(_.mappings.map(_.name)), Some(List("refund")))
        assertEquals(holders.map(_.username), List("dora"))
        assertEquals(byId.name, "clerk")
      }
    }
  }

  test("streams all users of a realm page by page") {
    withShop { shop =>
      for {
        ids    <- List("erin", "fred", "gina").traverse(name => shop.users.create(NewUser(name)))
        listed <-
          EitherT.liftF(shop.users.stream(UserQuery(briefRepresentation = Some(true)), pageSize = 2).map(_.username).compile.toList)
        _      <- ids.traverse(shop.users.delete)
      } yield assertEquals(listed.filter(Set("erin", "fred", "gina")).sorted, List("erin", "fred", "gina"))
    }
  }
}

object KeycloakAdminContainerTest {

  val image: String = "quay.io/keycloak/keycloak:26.8.2"

  def started(smtpPort: Int): KeycloakContainer = {
    Testcontainers.exposeHostPorts(smtpPort)
    val container = KeycloakContainer(image).withFeaturesEnabled("workflows")
    container.start()
    container.getKeycloakAdminClient.realms.create(shop(smtpPort))
    container
  }

  def mailServer(): GreenMail = {
    val server = GreenMail(ServerSetup.SMTP.dynamicPort())
    server.start()
    server
  }

  def ordersUuid(container: KeycloakContainer): String =
    container.getKeycloakAdminClient.realm("shop").clients.findByClientId("orders").asScala.map(_.getId).headOption.getOrElse("")

  private def shop(smtpPort: Int): RealmRepresentation = {
    val realm  = RealmRepresentation()
    val orders = ClientRepresentation()
    orders.setClientId("orders")
    orders.setPublicClient(false)
    val ui     = ClientRepresentation()
    ui.setClientId("shop-ui")
    ui.setPublicClient(true)
    ui.setDirectAccessGrantsEnabled(true)
    realm.setRealm("shop")
    realm.setEnabled(true)
    realm.setOrganizationsEnabled(true)
    realm.setSmtpServer(Map(
      "host" -> "host.testcontainers.internal",
      "port" -> smtpPort.toString,
      "from" -> "keycloak@shop.test"
    ).asJava)
    realm.setClients(List(orders, ui).asJava)
    realm
  }
}
