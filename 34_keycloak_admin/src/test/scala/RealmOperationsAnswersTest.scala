package dev.coilix.keycloak.admin

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ClientPolicies
import dev.coilix.keycloak.admin.model.ClientPolicy
import dev.coilix.keycloak.admin.model.ClientPolicyCondition
import dev.coilix.keycloak.admin.model.ClientPolicyExecutor
import dev.coilix.keycloak.admin.model.ClientProfile
import dev.coilix.keycloak.admin.model.ClientSessionStats
import dev.coilix.keycloak.admin.model.ClientType
import dev.coilix.keycloak.admin.model.Impersonation
import dev.coilix.keycloak.admin.model.ImportAction
import dev.coilix.keycloak.admin.model.ImportPolicy
import dev.coilix.keycloak.admin.model.ImportedResource
import dev.coilix.keycloak.admin.model.ImportedResourceType
import dev.coilix.keycloak.admin.model.PartialImportResult
import dev.coilix.keycloak.admin.model.UserConsent
import dev.coilix.keycloak.admin.model.UserId
import io.circe.Json
import munit.CatsEffectSuite
import org.http4s.Status

/** Reads the answers of the realm operations, localization, client policies and user operations as Keycloak 26 gives them. */
final class RealmOperationsAnswersTest extends CatsEffectSuite {

  private val ann = UserId("u1")

  private def answered[A](body: String)(call: RealmApi => EitherIO[KeycloakError, A]): IO[Either[KeycloakError, A]] =
    FakeKeycloak.of { case _ => FakeKeycloak.json(Status.Ok, body) }.flatMap(_.admin.flatMap(admin =>
      call(admin.realm("shop")).value
    ))

  test("reads the session counts of clients written as text") {
    answered("""[{"id":"c1","clientId":"shop-ui","active":"3","offline":"1"},{"id":"c2","clientId":"cli"}]""")(
      _.clientSessionStats
    ).map(found =>
      assertEquals(found, Right(List(ClientSessionStats("c1", "shop-ui", 3, 1), ClientSessionStats("c2", "cli"))))
    )
  }

  test("reads what a partial import did") {
    val body =
      """{"overwritten":0,"added":1,"skipped":1,"results":[{"action":"ADDED","resourceType":"USER","resourceName":"imp",
        |"id":"u9"},{"action":"SKIPPED","resourceType":"GROUP","resourceName":"north"}]}""".stripMargin
    answered(body)(_.partialImport(Json.obj(), ImportPolicy.Skip)).map(found =>
      assertEquals(
        found,
        Right(PartialImportResult(
          1,
          1,
          0,
          List(
            ImportedResource(ImportAction.Added, ImportedResourceType.User, "imp", Some("u9")),
            ImportedResource(ImportAction.Skipped, ImportedResourceType.Group, "north")
          )
        ))
      )
    )
  }

  test("reads the client policies with the global ones and their conditions") {
    val body =
      """{"policies":[{"name":"public-pkce","description":"PKCE","enabled":true,"conditions":[{"condition":"client-access-type",
        |"configuration":{"type":["public"]}}],"profiles":["strict"]}],"globalPolicies":[{"name":"builtin","enabled":false}]}""".stripMargin
    answered(body)(_.clientPolicies.policies(includeGlobal = true)).map(found =>
      assertEquals(
        found,
        Right(ClientPolicies(
          List(ClientPolicy(
            "public-pkce",
            Some("PKCE"),
            true,
            List(ClientPolicyCondition("client-access-type", Map("type" -> Json.arr(Json.fromString("public"))))),
            List("strict")
          )),
          List(ClientPolicy("builtin", enabled = false))
        ))
      )
    )
  }

  test("reads the client profiles with their executors") {
    val body =
      """{"profiles":[{"name":"strict","executors":[{"executor":"pkce-enforcer","configuration":{"auto-configure":"true"}}]}]}"""
    answered(body)(_.clientPolicies.profiles()).map(found =>
      assertEquals(
        found.map(_.profiles),
        Right(List(ClientProfile(
          "strict",
          executors = List(ClientPolicyExecutor("pkce-enforcer", Map("auto-configure" -> Json.fromString("true"))))
        )))
      )
    )
  }

  test("reads the client types under the names of Keycloak") {
    val body = """{"client-types":[],"global-client-types":[{"name":"sla","provider":"default","config":{}}]}"""
    answered(body)(_.clientTypes).map(found =>
      assertEquals(found.map(_.globalClientTypes), Right(List(ClientType("sla", "default"))))
    )
  }

  test("reads a client converted from a descriptor") {
    answered("""{"clientId":"tool","redirectUris":["https://tool.example/*"],"protocol":"openid-connect"}""")(
      _.convertClientDescription("""{"client_id":"tool"}""")
    ).map(found =>
      assertEquals(
        found.map(client => (client.clientId, client.redirectUris)),
        Right(("tool", Some(List("https://tool.example/*"))))
      )
    )
  }

  test("reads the texts of a locale and one text") {
    for {
      texts <- answered("""{"greeting":"Witaj"}""")(_.localization.texts("pl"))
      text  <- FakeKeycloak.of { case _ => FakeKeycloak.json(Status.Ok, "Witaj") }.flatMap(_.admin.flatMap(admin =>
                 admin.realm("shop").localization.text("pl", "greeting").value
               ))
    } yield {
      assertEquals(texts, Right(Map("greeting" -> "Witaj")))
      assertEquals(text, Right("Witaj"))
    }
  }

  test("reads the consents, impersonation and group count of a user") {
    for {
      consents      <- answered("""[{"clientId":"shop-ui","grantedClientScopes":["email"],"createdDate":1}]""")(_.users.consents(ann))
      impersonation <- answered("""{"redirect":"https://login.example/realms/shop/account","sameRealm":false}""")(
                         _.users.impersonate(ann)
                       )
      groups        <- answered("""{"count":2}""")(_.users.groupCount(ann))
    } yield {
      assertEquals(consents, Right(List(UserConsent("shop-ui", List("email"), Nil, Some(1L)))))
      assertEquals(impersonation, Right(Impersonation(Some("https://login.example/realms/shop/account"))))
      assertEquals(groups, Right(2L))
    }
  }
}
