package dev.coilix.keycloak.admin

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.GroupId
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
        (List("CUSTOM_TERMS", "UPDATE_PASSWORD"), Map("plant" -> List("7")), Map("manage" -> true, "impersonate" -> false))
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
        Right(List(("password", Some("My password"), true)))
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
        ("shop", Some(300), Some("MULTIPLE"), Some(30))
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
        Right(List(("LOGIN_ERROR", Some(UserId("u1")), Some("invalid_user_credentials"), Some("openid-connect"))))
      )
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
        Right(List(("CREATE", Some("users/u1"), Some("provisioner"), None)))
      )
    }
  }

  test("reads the keys of a realm with the active key of each algorithm") {
    val body =
      """{"active":{"RS256":"k1","HS512":"k2"},"keys":[{"providerId":"p1","providerPriority":100,"kid":"k1","status":"ACTIVE","type":"RSA","algorithm":"RS256","publicKey":"MIIB","use":"SIG","validTo":1893456000000}]}"""
    answered(body)(_.keys).map { found =>
      assertEquals(
        found.map(keys => (keys.active("RS256"), keys.keys.map(key => (key.kid, key.use, key.status)))),
        Right(("k1", List(("k1", Some("SIG"), Some("ACTIVE")))))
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

  test("refuses a user without id with the path of the missing field") {
    answered("""{"username":"ann"}""")(_.users.get(UserId("u1"))).map {
      case Left(KeycloakError.Unreadable(operation, reason)) =>
        assertEquals(operation.toString, "GET /admin/realms/{realm}/users/{user-id}")
        assert(reason.contains(".id"), reason)
      case other                                             => fail(s"Expected Unreadable, got $other")
    }
  }
}
