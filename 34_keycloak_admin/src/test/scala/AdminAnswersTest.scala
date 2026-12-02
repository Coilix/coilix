package dev.coilix.keycloak.admin

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.BruteForceStrategy
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.CredentialType
import dev.coilix.keycloak.admin.model.EventType
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.KeyStatus
import dev.coilix.keycloak.admin.model.KeyUse
import dev.coilix.keycloak.admin.model.OperationType
import dev.coilix.keycloak.admin.model.RequiredActionAlias
import dev.coilix.keycloak.admin.model.RoleComposites
import dev.coilix.keycloak.admin.model.UserId
import io.circe.Json
import munit.CatsEffectSuite
import org.http4s.Status

/** Reads answers shaped as Keycloak 26 sends them into the models, including fields Keycloak leaves out. */
final class AdminAnswersTest extends CatsEffectSuite {

  private def answered[A](body: String)(call: RealmApi => EitherIO[KeycloakError, A]): IO[Either[KeycloakError, A]] =
    FakeKeycloak.of { case _ => FakeKeycloak.json(Status.Ok, body) }.flatMap(_.admin.flatMap(admin =>
      call(admin.realm("shop")).value
    ))

  test("reads a user with its user profile, consents, custom required actions and access") {
    val body =
      """{"id":"u1","username":"ann","email":"ann@example.com","emailVerified":true,"enabled":true,"createdTimestamp":1767225600000,
        |"attributes":{"plant":["7"]},"requiredActions":["CUSTOM_TERMS","UPDATE_PASSWORD"],
        |"clientConsents":[{"clientId":"shop-ui","grantedClientScopes":["email"],"createdDate":1767225600000}],
        |"userProfileMetadata":{"attributes":[{"name":"email","displayName":"${email}","required":true,"readOnly":false,
        |"annotations":{"inputType":"html5-email"},"validators":{"email":{"ignore.empty.value":true},"length":{"max":255}},"multivalued":false}],
        |"groups":[{"name":"user-metadata","displayHeader":"User metadata","annotations":{}}]},
        |"access":{"manage":true,"impersonate":false}}""".stripMargin
    answered(body)(_.users.get(UserId("u1"), profileMetadata = true)).map { found =>
      val user  = found.fold(error => fail(error.message), identity)
      assertEquals(
        (user.requiredActions, user.attributes, user.access),
        (
          List(RequiredActionAlias.Other("CUSTOM_TERMS"), RequiredActionAlias.UpdatePassword),
          Map("plant"  -> List("7")),
          Map("manage" -> true, "impersonate" -> false)
        )
      )
      assertEquals(
        user.clientConsents.map(consent => (consent.clientId, consent.grantedClientScopes, consent.grantedRealmRoles)),
        List(("shop-ui", List("email"), Nil))
      )
      val email = user.userProfileMetadata.flatMap(_.attributes.headOption)
      assertEquals(
        email.map(attribute => (attribute.name, attribute.required, attribute.annotations)),
        Some(("email", true, Map("inputType" -> Json.fromString("html5-email"))))
      )
      assertEquals(email.map(_.validators("length")), Some(Map("max" -> Json.fromInt(255))))
      assertEquals(user.userProfileMetadata.map(_.groups.map(_.displayHeader)), Some(List(Some("User metadata"))))
    }
  }

  test("reads the sessions of a user with their clients") {
    val body =
      """[{"id":"s1","username":"ann","userId":"u1","ipAddress":"10.0.0.7","start":1767225600000,"lastAccess":1767229200000,"rememberMe":true,"clients":{"c1":"shop-ui"}}]"""
    answered(body)(_.users.sessions(UserId("u1"))).map { found =>
      assertEquals(
        found.map(_.map(session =>
          (
            session.userId,
            session.ipAddress,
            session.lastAccess - session.start,
            session.rememberMe,
            session.clients,
            session.transientUser
          )
        )),
        Right(List((UserId("u1"), Some("10.0.0.7"), 3600000L, true, Map("c1" -> "shop-ui"), false)))
      )
    }
  }

  test("reads credentials without secrets, with their public data as text") {
    val body =
      """[{"id":"cr1","type":"password","userLabel":"My password","createdDate":1767225600000,"credentialData":"{\"hashIterations\":5,\"algorithm\":\"argon2\"}"}]"""
    answered(body)(_.users.credentials(UserId("u1"))).map { found =>
      assertEquals(
        found.map(_.map(credential =>
          (credential.`type`, credential.userLabel, credential.credentialData.exists(_.contains("argon2")))
        )),
        Right(List((CredentialType.Password, Some("My password"), true)))
      )
    }
  }

  test("reads groups with their subgroups, parent and attributes") {
    val body =
      """[{"id":"g1","name":"staff","path":"/staff","subGroupCount":1,"subGroups":[{"id":"g2","name":"parts","path":"/staff/parts","parentId":"g1","realmRoles":["clerk"]}],"attributes":{"plant":["7"]},"access":{"view":true}}]"""
    answered(body)(_.users.groups(UserId("u1"))).map { found =>
      val staff = found.toOption.flatMap(_.headOption)
      assertEquals(
        staff.map(group => (group.subGroupCount, group.attributes, group.access)),
        Some((Some(1L), Map("plant" -> List("7")), Map("view" -> true)))
      )
      assertEquals(
        staff.map(_.subGroups.map(sub => (sub.path, sub.parentId, sub.realmRoles))),
        Some(List((Some("/staff/parts"), Some(GroupId("g1")), List("clerk"))))
      )
    }
  }

  test("reads the role mappings of a user by realm and client") {
    val body =
      """{"realmMappings":[{"id":"r1","name":"clerk","containerId":"shop"}],"clientMappings":{"orders":{"id":"c1","client":"orders","mappings":[{"id":"r2","name":"refund","clientRole":true,"containerId":"c1"}]}}}"""
    answered(body)(_.users.roles(UserId("u1")).all).map { found =>
      val mappings = found.fold(error => fail(error.message), identity)
      assertEquals(mappings.realmMappings.map(role => (role.name, role.containerId)), List(("clerk", Some("shop"))))
      assertEquals(
        mappings.clientMappings.view.mapValues(client => (client.id, client.mappings.map(r => (r.name, r.clientRole)))).toMap,
        Map("orders" -> (ClientUuid("c1"), List(("refund", true))))
      )
    }
  }

  test("reads a composite role with the composites of realm and clients") {
    val body =
      """{"id":"r3","name":"manager","composite":true,"composites":{"realm":["clerk"],"client":{"orders":["refund"]}},"attributes":{"level":["2"]}}"""
    answered(body)(_.roles.get("manager")).map { found =>
      assertEquals(
        found.map(role => (role.composite, role.composites, role.attributes)),
        Right((true, Some(RoleComposites(List("clerk"), Map("orders" -> List("refund")))), Map("level" -> List("2"))))
      )
    }
  }

  test("reads the settings of a realm, with its default role and masked e-mail server") {
    val body =
      """{"id":"6f1c","realm":"shop","displayName":"Shop","enabled":true,"sslRequired":"external","accessTokenLifespan":300,
        |"registrationAllowed":false,"bruteForceProtected":true,"bruteForceStrategy":"MULTIPLE","failureFactor":30,
        |"passwordPolicy":"length(12) and notUsername","defaultRole":{"id":"r0","name":"default-roles-shop","composite":true},
        |"smtpServer":{"host":"smtp.example.com","password":"**********"},"supportedLocales":["en","pl"],"internationalizationEnabled":true,
        |"attributes":{"frontendUrl":"https://login.example.com"},"keycloakVersion":"26.8.2","organizationsEnabled":false}""".stripMargin
    answered(body)(_.get).map { found =>
      val realm = found.fold(error => fail(error.message), identity)
      assertEquals(
        (realm.realm, realm.accessTokenLifespan, realm.bruteForceStrategy, realm.failureFactor),
        ("shop", Some(300), Some(BruteForceStrategy.Multiple), Some(30))
      )
      assertEquals(realm.defaultRole.map(role => (role.name, role.composite)), Some(("default-roles-shop", true)))
      assertEquals(realm.smtpServer.flatMap(_.get("password")), Some("**********"))
      assertEquals(
        (realm.supportedLocales, realm.keycloakVersion, realm.verifyEmail),
        (Some(List("en", "pl")), Some("26.8.2"), None)
      )
    }
  }

  test("reads realms listed briefly with only their names") {
    answered("""[{"id":"1","realm":"master","displayName":"Keycloak"},{"id":"2","realm":"shop"}]""")(realm =>
      realm.client.realms.list()
    )
      .map(found =>
        assertEquals(
          found.map(_.map(realm => (realm.realm, realm.displayName, realm.enabled))),
          Right(List(("master", Some("Keycloak"), None), ("shop", None, None)))
        )
      )
  }

  test("reads user events with their error and details") {
    val body =
      """[{"id":"e1","time":1767225600000,"type":"LOGIN_ERROR","realmId":"6f1c","clientId":"shop-ui","userId":"u1","ipAddress":"10.0.0.7","error":"invalid_user_credentials","details":{"auth_method":"openid-connect","username":"ann"}}]"""
    answered(body)(_.events()).map { found =>
      assertEquals(
        found.map(_.map(event => (event.`type`, event.userId, event.error, event.details.get("auth_method")))),
        Right(List((EventType.LoginError, Some(UserId("u1")), Some("invalid_user_credentials"), Some("openid-connect"))))
      )
    }
  }

  test("reads an event type that Keycloak gained after this client, or an extension added, as Other") {
    val body = """[{"id":"e2","time":1767225600000,"type":"LOYALTY_POINTS_GRANTED","realmId":"6f1c"}]"""
    answered(body)(_.events()).map { found =>
      assertEquals(found.map(_.map(_.`type`)), Right(List(EventType.Other("LOYALTY_POINTS_GRANTED"))))
    }
  }

  test("reads admin events with who made the change") {
    val body =
      """[{"time":1767225600000,"realmId":"6f1c","authDetails":{"realmId":"master","clientId":"provisioner","userId":"sa1","ipAddress":"10.0.0.9"},"operationType":"CREATE","resourceType":"USER","resourcePath":"users/u1"}]"""
    answered(body)(_.adminEvents()).map { found =>
      assertEquals(
        found.map(_.map(event =>
          (event.operationType, event.resourcePath, event.authDetails.flatMap(_.clientId), event.representation)
        )),
        Right(List((OperationType.Create, Some("users/u1"), Some("provisioner"), None)))
      )
    }
  }

  test("reads the keys of a realm with the active key of each algorithm") {
    val body =
      """{"active":{"RS256":"k1","HS512":"k2"},"keys":[{"providerId":"p1","providerPriority":100,"kid":"k1","status":"ACTIVE","type":"RSA","algorithm":"RS256","publicKey":"MIIB","use":"SIG","validTo":1893456000000}]}"""
    answered(body)(_.keys).map { found =>
      assertEquals(
        found.map(keys => (keys.active("RS256"), keys.keys.map(key => (key.kid, key.use, key.status)))),
        Right(("k1", List(("k1", Some(KeyUse.Signature), Some(KeyStatus.Active)))))
      )
    }
  }

  test("reads the clients told about a logout of all sessions") {
    answered("""{"successRequests":["https://shop.example.com/logout"],"failedRequests":[]}""")(_.logoutAll)
      .map(found =>
        assertEquals(
          found.map(result => (result.successRequests, result.failedRequests)),
          Right((List("https://shop.example.com/logout"), Nil))
        )
      )
  }

  test("reads the count of groups from its object") {
    answered("""{"count":7}""")(_.groups.count()).assertEquals(Right(7L))
  }

  test("reads a confidential client with its mappers and keeps its secret out of toString") {
    val body =
      """{"id":"c1","clientId":"orders","name":"Orders","enabled":true,"clientAuthenticatorType":"client-secret","secret":"s3cr3t-value",
        |"redirectUris":["https://shop.example.com/*"],"webOrigins":["+"],"publicClient":false,"serviceAccountsEnabled":true,
        |"protocol":"openid-connect","attributes":{"pkce.code.challenge.method":"S256"},"fullScopeAllowed":false,
        |"protocolMappers":[{"id":"m1","name":"plant","protocol":"openid-connect","protocolMapper":"oidc-usermodel-attribute-mapper","config":{"claim.name":"plant"}}],
        |"defaultClientScopes":["profile","email"],"optionalClientScopes":["phone"],"access":{"configure":true}}""".stripMargin
    answered(body)(_.clients.get(ClientUuid("c1"))).map { found =>
      val client = found.fold(error => fail(error.message), identity)
      assertEquals(client.secret.map(_.value), Some("s3cr3t-value"))
      assert(!client.toString.contains("s3cr3t-value"), client.toString)
      assertEquals(
        (client.publicClient, client.serviceAccountsEnabled, client.fullScopeAllowed),
        (Some(false), Some(true), Some(false))
      )
      assertEquals(
        client.protocolMappers.map(_.map(mapper => (mapper.name, mapper.config))),
        Some(List(("plant", Map("claim.name" -> "plant"))))
      )
      assertEquals((client.defaultClientScopes, client.access), (Some(List("profile", "email")), Some(Map("configure" -> true))))
    }
  }

  test("reads the secret of a client and its absence after rotation") {
    for {
      secret  <- answered("""{"type":"secret","value":"abc"}""")(_.clients.secret(ClientUuid("c1")))
      rotated <- answered("")(_.clients.rotatedSecret(ClientUuid("c1")))
    } yield {
      assertEquals(secret.map(_.value.value), Right("abc"))
      assertEquals(rotated, Right(None))
    }
  }

  test("reads a generated key pair with its private key as a secret") {
    answered("""{"privateKey":"MIIEv","publicKey":"MIIBI","certificate":"MIIC","kid":"k9"}""")(_.clients.generateCertificate(
      ClientUuid("c1"),
      "jwt.credential"
    ))
      .map(found =>
        assertEquals(
          found.map(cert => (cert.privateKey.map(_.value), cert.kid, cert.jwks)),
          Right((Some("MIIEv"), Some("k9"), None))
        )
      )
  }

  test("reads the mappers that apply to the tokens of a client") {
    val body =
      """[{"mapperId":"m1","mapperName":"email","containerId":"s1","containerName":"email","containerType":"client-scope","protocolMapper":"oidc-usermodel-property-mapper"}]"""
    answered(body)(_.clients.evaluateMappers(ClientUuid("c1"))).map { found =>
      assertEquals(
        found.map(_.map(mapper => (mapper.mapperName, mapper.containerType))),
        Right(List(("email", Some("client-scope"))))
      )
    }
  }

  test("reads a created initial access token with its secret") {
    answered("""{"id":"t1","token":"eyJhbGciOi","timestamp":1767225600,"expiration":3600,"count":5,"remainingCount":5}""")(
      _.clients.createInitialAccessToken(model.NewInitialAccessToken(3600, 5))
    ).map(found =>
      assertEquals(found.map(token => (token.token.map(_.value), token.remainingCount)), Right((Some("eyJhbGciOi"), Some(5))))
    )
  }

  test("reads a client scope with its attributes and mappers") {
    val body =
      """{"id":"s1","name":"plant","protocol":"openid-connect","attributes":{"include.in.token.scope":"true"},"protocolMappers":[{"name":"plant","protocol":"openid-connect","protocolMapper":"oidc-usermodel-attribute-mapper"}]}"""
    answered(body)(_.clientScopes.get(model.ClientScopeId("s1"))).map { found =>
      assertEquals(
        found.map(scope => (scope.attributes, scope.protocolMappers.map(m => (m.id, m.config)))),
        Right((Map("include.in.token.scope" -> "true"), List((None, Map.empty))))
      )
    }
  }

  test("reads an identity provider with its masked secret and the types Keycloak sets") {
    val body =
      """{"alias":"corp","displayName":"Corporate","internalId":"9d1","providerId":"oidc","enabled":true,"trustEmail":true,
        |"firstBrokerLoginFlowAlias":"first broker login","config":{"clientId":"shop","clientSecret":"**********","syncMode":"IMPORT"},
        |"types":["USER_AUTHENTICATION"]}""".stripMargin
    answered(body)(_.identityProviders.get("corp")).map { found =>
      val provider = found.fold(error => fail(error.message), identity)
      assertEquals((provider.internalId, provider.trustEmail, provider.storeToken), (Some("9d1"), true, false))
      assertEquals((provider.config.get("clientSecret"), provider.types), (Some("**********"), List("USER_AUTHENTICATION")))
    }
  }

  test("reads the mapper types of a provider with the settings they accept") {
    val body =
      """{"oidc-user-attribute-idp-mapper":{"id":"oidc-user-attribute-idp-mapper","name":"Attribute Importer","category":"Attribute Importer",
        |"properties":[{"name":"claim","label":"Claim","type":"String","required":false},{"name":"syncMode","type":"List","defaultValue":"INHERIT","options":["INHERIT","IMPORT"]}]}}""".stripMargin
    answered(body)(_.identityProviders.mapperTypes("corp")).map { found =>
      val importer = found.toOption.flatMap(_.get("oidc-user-attribute-idp-mapper"))
      assertEquals(
        importer.map(_.properties.map(p => (p.name, p.defaultValue, p.options))),
        Some(List(("claim", None, Nil), ("syncMode", Some(Json.fromString("INHERIT")), List("INHERIT", "IMPORT"))))
      )
    }
  }

  test("reads a flow with its executions and the executions as the console lists them") {
    val flow  =
      """{"id":"f1","alias":"browser","description":"Browser based authentication","providerId":"basic-flow","topLevel":true,"builtIn":true,
        |"authenticationExecutions":[{"authenticator":"auth-cookie","authenticatorFlow":false,"requirement":"ALTERNATIVE","priority":10},
        |{"authenticatorFlow":true,"requirement":"ALTERNATIVE","priority":30,"flowAlias":"forms"}]}""".stripMargin
    val infos =
      """[{"id":"e1","requirement":"ALTERNATIVE","displayName":"Cookie","requirementChoices":["REQUIRED","ALTERNATIVE","DISABLED"],"configurable":false,"providerId":"auth-cookie","level":0,"index":0,"priority":10},
        |{"id":"e2","requirement":"ALTERNATIVE","displayName":"forms","authenticationFlow":true,"flowId":"f2","level":0,"index":1}]""".stripMargin
    for {
      read   <- answered(flow)(_.authentication.flow("f1"))
      listed <- answered(infos)(_.authentication.executions("browser"))
    } yield {
      assertEquals(
        read.map(f => (f.builtIn, f.authenticationExecutions.map(e => (e.authenticator, e.flowAlias)))),
        Right((true, List((Some("auth-cookie"), None), (None, Some("forms")))))
      )
      assertEquals(
        listed.map(_.map(e => (e.id, e.authenticationFlow, e.requirementChoices.size))),
        Right(List(("e1", false, 3), ("e2", true, 0)))
      )
    }
  }

  test("reads the required actions, the unregistered ones and the authenticators") {
    for {
      actions        <-
        answered(
          """[{"alias":"CONFIGURE_TOTP","name":"Configure OTP","providerId":"CONFIGURE_TOTP","enabled":true,"defaultAction":false,"priority":10,"config":{}}]"""
        )(_.requiredActions.list)
      unregistered   <- answered("""[{"providerId":"delete_account","name":"Delete Account"}]""")(_.requiredActions.unregistered)
      authenticators <- answered("""[{"id":"auth-otp-form","displayName":"OTP Form","description":"Validates a OTP"}]""")(
                          _.authentication.authenticatorProviders
                        )
    } yield {
      assertEquals(
        actions.map(_.map(action => (action.alias, action.priority))),
        Right(List((RequiredActionAlias.ConfigureTotp, Some(10))))
      )
      assertEquals(unregistered.map(_.map(_.providerId)), Right(List(RequiredActionAlias.DeleteAccount)))
      assertEquals(authenticators.map(_.map(_.displayName)), Right(List(Some("OTP Form"))))
    }
  }

  test("reads the server info with its system, profile, themes and policy rules") {
    val body =
      """{"systemInfo":{"version":"26.8.2","uptimeMillis":5000,"javaVersion":"21.0.5","osName":"Linux"},"memoryInfo":{"total":1024,"used":512,"free":512,"freePercentage":50},
        |"profileInfo":{"name":"community","disabledFeatures":["scripts"],"previewFeatures":["admin-fine-grained-authz"]},
        |"themes":{"login":[{"name":"keycloak.v2","locales":["en","pl"]}]},"passwordPolicies":[{"id":"length","displayName":"Minimum length","configType":"int","defaultValue":"8","multipleSupported":false}],
        |"enums":{"sslRequired":["all","external","none"]},"componentTypes":{"org.keycloak.keys.KeyProvider":[{"id":"rsa-generated","helpText":"Generates RSA keys","properties":[{"name":"keySize","type":"List","defaultValue":"2048"}]}]},
        |"providers":{"theme":{"internal":false,"providers":{}}}}""".stripMargin
    answered(body)(_.client.serverInfo).map { found =>
      val info = found.fold(error => fail(error.message), identity)
      assertEquals((info.systemInfo.map(_.version), info.memoryInfo.map(_.freePercentage)), (Some("26.8.2"), Some(50L)))
      assertEquals(info.profileInfo.map(_.disabledFeatures), Some(List("scripts")))
      assertEquals(info.themes("login").map(theme => (theme.name, theme.locales)), List(("keycloak.v2", List("en", "pl"))))
      assertEquals(info.passwordPolicies.map(policy => (policy.id, policy.configType)), List(("length", Some("int"))))
      assertEquals(info.componentTypes("org.keycloak.keys.KeyProvider").map(_.properties.map(_.name)), List(List("keySize")))
      assert(info.providers.contains("theme"))
    }
  }

  test("reads the user profile with validations, permissions and required roles") {
    val body =
      """{"attributes":[{"name":"email","displayName":"${email}","validations":{"email":{},"length":{"max":255}},"required":{"roles":["user"]},
        |"permissions":{"view":["admin","user"],"edit":["admin","user"]},"multivalued":false},{"name":"plant","selector":{"scopes":["plant"]},"group":"work"}],
        |"groups":[{"name":"work","displayHeader":"Work"}],"unmanagedAttributePolicy":"ADMIN_VIEW"}""".stripMargin
    answered(body)(_.userProfile.config).map { found =>
      val profile = found.fold(error => fail(error.message), identity)
      assertEquals(
        profile.attributes.map(a => (a.name, a.required.map(_.roles), a.selector.map(_.scopes))),
        List(("email", Some(List("user")), None), ("plant", None, Some(List("plant"))))
      )
      assertEquals(profile.attributes.headOption.map(_.validations("length")), Some(Map("max" -> Json.fromInt(255))))
      assertEquals(
        (profile.groups.map(_.displayHeader), profile.unmanagedAttributePolicy),
        (List(Some("Work")), Some("ADMIN_VIEW"))
      )
    }
  }

  test("reads the result of a synchronization and the lockout of a user") {
    for {
      synced <-
        answered(
          """{"ignored":false,"added":3,"updated":1,"removed":0,"failed":1,"status":"3 imported users, 1 updated users, 1 users failed sync!"}"""
        )(_.userStorage.sync("l1"))
      locked <- answered("""{"numFailures":5,"disabled":true,"lastIPFailure":"10.0.0.7","lastFailure":1767225600000}""")(
                  _.attackDetection.status(UserId("u1"))
                )
    } yield {
      assertEquals(synced.map(result => (result.added, result.updated, result.failed)), Right((3, 1, 1)))
      assertEquals(
        locked.map(status => (status.numFailures, status.disabled, status.lastIPFailure)),
        Right((5, true, Some("10.0.0.7")))
      )
    }
  }

  test("reads a component with its multi-valued settings and the name of a federation without one") {
    for {
      component <-
        answered(
          """{"id":"l1","name":"corp","providerId":"ldap","providerType":"org.keycloak.storage.UserStorageProvider","parentId":"r1","config":{"usersDn":["ou=people,dc=example,dc=com"],"enabled":["true"]}}"""
        )(_.components.get("l1"))
      unnamed   <- answered("""{"id":"l1"}""")(_.userStorage.name("l1"))
    } yield {
      assertEquals(
        component.map(c => (c.parentId, c.config.get("usersDn"))),
        Right((Some("r1"), Some(List("ou=people,dc=example,dc=com"))))
      )
      assertEquals(unnamed, Right("l1"))
    }
  }

  test("does not show the password of an LDAP test") {
    assert(!model.LdapConnectionTest(
      connectionUrl  = "ldap://x",
      bindCredential = Some(dev.coilix.config.valuetype.Secret("pw"))
    ).toString.contains("pw,"))
  }

  test("refuses a user without id with the path of the missing field") {
    answered("""{"username":"ann"}""")(_.users.get(UserId("u1"))).map {
      case Left(KeycloakError.Unreadable(operation, reason)) =>
        assertEquals(operation.toString, "GET /admin/realms/{realm}/users/{user-id}")
        assert(reason.contains(".id"), reason)
      case other                                             => fail(s"Expected Unreadable, got $other")
    }
  }
}
