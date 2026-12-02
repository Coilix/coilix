package dev.coilix.keycloak.admin

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.AuthorizationResource
import dev.coilix.keycloak.admin.model.AuthorizationScope
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.DecisionEffect
import dev.coilix.keycloak.admin.model.DecisionStrategy
import dev.coilix.keycloak.admin.model.Policy
import dev.coilix.keycloak.admin.model.PolicyEnforcementMode
import dev.coilix.keycloak.admin.model.PolicyGroup
import dev.coilix.keycloak.admin.model.PolicyLogic
import dev.coilix.keycloak.admin.model.PolicyRole
import dev.coilix.keycloak.admin.model.PolicyRule
import dev.coilix.keycloak.admin.model.ResourceOwner
import io.circe.Json
import io.circe.jawn
import io.circe.syntax.*
import munit.CatsEffectSuite
import org.http4s.Status

/** Reads the authorization services as Keycloak 26 answers them and writes policies as it expects them. */
final class AuthorizationAnswersTest extends CatsEffectSuite {

  private val orders = ClientUuid("c1")

  private def answered[A](body: String)(call: AuthorizationApi => EitherIO[KeycloakError, A]): IO[Either[KeycloakError, A]] =
    FakeKeycloak.of { case _ => FakeKeycloak.json(Status.Ok, body) }.flatMap(_.admin.flatMap(admin =>
      call(admin.realm("shop").clients.authorization(orders)).value
    ))

  private def parsed(text: String): Json = jawn.parse(text).fold(failure => fail(failure.message), identity)

  test("reads a resource with its id, owner, scopes and attributes under the names of Keycloak") {
    val body =
      """{"name":"invoice","type":"urn:orders:invoice","owner":{"id":"c1","name":"orders"},"ownerManagedAccess":false,
        |"attributes":{"plant":["north"]},"_id":"r1","uris":["/invoices/*"],"icon_uri":"https://example.com/i.png",
        |"scopes":[{"id":"s1","name":"view"}]}""".stripMargin
    answered(body)(_.resources.get("r1")).map { found =>
      assertEquals(
        found,
        Right(
          AuthorizationResource(
            id         = Some("r1"),
            name       = "invoice",
            `type`     = Some("urn:orders:invoice"),
            uris       = List("/invoices/*"),
            scopes     = List(AuthorizationScope(Some("s1"), "view")),
            iconUri    = Some("https://example.com/i.png"),
            owner      = Some(ResourceOwner(Some("c1"), Some("orders"))),
            attributes = Map("plant" -> List("north"))
          )
        )
      )
    }
  }

  test("writes a resource with the field names of Keycloak") {
    val resource = AuthorizationResource(id = Some("r1"), name = "invoice", iconUri = Some("i.png"))
    assertEquals(
      resource.asJson.deepDropNullValues.asObject.map(fields => (fields.keys.toList, fields("_id"), fields("icon_uri"))),
      Some((
        List("name", "uris", "scopes", "ownerManagedAccess", "attributes", "_id", "icon_uri"),
        Some(Json.fromString("r1")),
        Some(Json.fromString("i.png"))
      ))
    )
  }

  test("writes a policy with its rule beside the common fields and the type of the rule") {
    val policy =
      Policy("clerks", PolicyRule.Role(List(PolicyRole("clerk", required = true))), decisionStrategy = DecisionStrategy.Affirmative)
    assertEquals(
      policy.asJson.deepDropNullValues,
      parsed(
        """{"name":"clerks","logic":"POSITIVE","decisionStrategy":"AFFIRMATIVE","roles":[{"id":"clerk","required":true}],"type":"role"}"""
      )
    )
  }

  test("reads policies of each type by their type and keeps the fields of an unknown type") {
    val group  =
      """{"id":"p1","name":"northern","type":"group","logic":"NEGATIVE","decisionStrategy":"UNANIMOUS","groupsClaim":"groups","groups":[{"id":"g1","extendChildren":true}]}"""
    val time   =
      """{"id":"p2","name":"office hours","type":"time","logic":"POSITIVE","decisionStrategy":"UNANIMOUS","notBefore":"2026-01-01 00:00:00","hour":"8","hourEnd":"17"}"""
    val custom =
      """{"id":"p3","name":"scripted","type":"script-check.js","logic":"POSITIVE","decisionStrategy":"UNANIMOUS","code":"$evaluation.grant();"}"""
    assertEquals(
      List(group, time, custom).map(text => parsed(text).as[Policy].map(policy => (policy.id, policy.logic, policy.rule))),
      List(
        Right((
          Some("p1"),
          PolicyLogic.Negative,
          PolicyRule.Group(List(PolicyGroup(Some("g1"), extendChildren = true)), Some("groups"))
        )),
        Right((
          Some("p2"),
          PolicyLogic.Positive,
          PolicyRule.Time(notBefore = Some("2026-01-01 00:00:00"), hour = Some("8"), hourEnd = Some("17"))
        )),
        Right((
          Some("p3"),
          PolicyLogic.Positive,
          PolicyRule.Custom("script-check.js", io.circe.JsonObject("code" -> Json.fromString("$evaluation.grant();")))
        ))
      )
    )
  }

  test("writes a custom rule with its own fields and its type") {
    val policy = Policy("scripted", PolicyRule.Custom("script-check.js", io.circe.JsonObject("code" -> Json.fromString("x"))))
    assertEquals(policy.asJson.hcursor.downField("type").as[String], Right("script-check.js"))
    assertEquals(policy.asJson.hcursor.downField("code").as[String], Right("x"))
  }

  test("refuses a policy whose rule lacks a field its type needs, with the path of the field") {
    val regex = parsed("""{"name":"plant claim","type":"regex","pattern":"^north$"}""")
    assertEquals(regex.as[Policy].left.map(_.message), Left("Missing required field at .targetClaim"))
  }

  test("refuses a rule without a type") {
    assertEquals(parsed("""{"roles":[]}""").as[PolicyRule].left.map(_.message), Left("Missing required field"))
  }

  test("reads a scope permission with the resources, scopes and policies Keycloak lists apart") {
    val permission = """{"id":"x1","name":"view invoices","type":"scope","logic":"POSITIVE","decisionStrategy":"AFFIRMATIVE"}"""
    FakeKeycloak.of {
      case call if call.path.endsWith("/permission/x1")                    => FakeKeycloak.json(Status.Ok, permission)
      case call if call.path.endsWith("/permission/scope/x1")              => FakeKeycloak.json(Status.Ok, permission)
      case call if call.path.endsWith("/permission/x1/associatedPolicies") =>
        FakeKeycloak.json(Status.Ok, """[{"id":"p1","name":"clerks","type":"role","config":{}}]""")
      case call if call.path.endsWith("/permission/x1/resources")          =>
        FakeKeycloak.json(Status.Ok, """[{"name":"invoice","_id":"r1"}]""")
      case call if call.path.endsWith("/permission/x1/scopes")             =>
        FakeKeycloak.json(Status.Ok, """[{"id":"s1","name":"view"}]""")
    }.flatMap(_.admin.flatMap(_.realm("shop").clients.authorization(orders).permissions.get("x1").value)).map { found =>
      assertEquals(
        found.map(policy => (policy.decisionStrategy, policy.rule)),
        Right((DecisionStrategy.Affirmative, PolicyRule.ScopePermission(List("r1"), List("s1"), None, List("p1"))))
      )
    }
  }

  test("reads an aggregate policy with its policies and a resource permission with its resources") {
    FakeKeycloak.of {
      case call if call.path.endsWith("/policy/a1")                        =>
        FakeKeycloak.json(Status.Ok, """{"id":"a1","name":"both","type":"aggregate","config":{}}""")
      case call if call.path.endsWith("/policy/aggregate/a1")              =>
        FakeKeycloak.json(Status.Ok, """{"id":"a1","name":"both","type":"aggregate","decisionStrategy":"CONSENSUS"}""")
      case call if call.path.endsWith("/policy/a1/associatedPolicies")     =>
        FakeKeycloak.json(
          Status.Ok,
          """[{"id":"p1","name":"clerks","type":"role"},{"id":"p2","name":"office hours","type":"time"}]"""
        )
      case call if call.path.endsWith("/permission/x2")                    =>
        FakeKeycloak.json(Status.Ok, """{"id":"x2","name":"all invoices","type":"resource","resourceType":"urn:orders:invoice"}""")
      case call if call.path.endsWith("/permission/resource/x2")           =>
        FakeKeycloak.json(Status.Ok, """{"id":"x2","name":"all invoices","type":"resource","resourceType":"urn:orders:invoice"}""")
      case call if call.path.endsWith("/permission/x2/associatedPolicies") =>
        FakeKeycloak.json(Status.Ok, """[{"id":"p1","name":"clerks","type":"role"}]""")
      case call if call.path.endsWith("/permission/x2/resources")          => FakeKeycloak.json(Status.Ok, "[]")
    }.flatMap(_.admin.flatMap { admin =>
      val authorization = admin.realm("shop").clients.authorization(orders)
      authorization.policies.get("a1").product(authorization.permissions.get("x2")).value
    }).map { found =>
      assertEquals(
        found.map((aggregate, permission) => (aggregate.decisionStrategy, aggregate.rule, permission.rule)),
        Right((
          DecisionStrategy.Consensus,
          PolicyRule.Aggregate(List("p1", "p2")),
          PolicyRule.ResourcePermission(Nil, Some("urn:orders:invoice"), List("p1"))
        ))
      )
    }
  }

  test("reads no policies when Keycloak answers a search or a list without content") {
    FakeKeycloak.of { case _ => FakeKeycloak.json(Status.NoContent, "") }.flatMap(_.admin.flatMap { admin =>
      val permissions = admin.realm("shop").clients.authorization(orders).permissions
      permissions.find("none").product(permissions.list()).value
    }).map(found => assertEquals(found, Right((None, Nil))))
  }

  test("reads an evaluation with the decision of each resource and of the policies behind it") {
    val body =
      """{"results":[{"resource":{"name":"invoice with scopes [view]","_id":"r1"},"scopes":[{"id":"s1","name":"view"}],
        |"policies":[{"policy":{"id":"x1","name":"view invoices","type":"scope","resources":["invoice"],"scopes":["view"],
        |"logic":"POSITIVE","decisionStrategy":"AFFIRMATIVE","config":{}},"status":"PERMIT","associatedPolicies":[{"policy":
        |{"id":"p1","name":"clerks","type":"role","resources":[],"scopes":[],"logic":"POSITIVE","decisionStrategy":"UNANIMOUS",
        |"config":{}},"status":"DENY","associatedPolicies":[],"scopes":[]}],"scopes":[]}],"status":"PERMIT",
        |"allowedScopes":[{"id":"s1","name":"view"}],"deniedScopes":[]}],"entitlements":false,"status":"PERMIT",
        |"rpt":{"aud":"orders","sub":"u1"}}""".stripMargin
    answered(body)(_.policies.evaluate(dev.coilix.keycloak.admin.model.PolicyEvaluation(userId = Some("u1")))).map { found =>
      val result   = found.fold(error => fail(error.message), identity)
      val decision = result.results.head
      assertEquals(
        (result.status, decision.resource.flatMap(_.id), decision.allowedScopes.map(_.name)),
        (DecisionEffect.Permit, Some("r1"), List("view"))
      )
      assertEquals(
        decision.policies.map(policy => (policy.policy.name, policy.policy.resources, policy.associatedPolicies.map(_.status))),
        List(("view invoices", List("invoice"), List(DecisionEffect.Deny)))
      )
      assertEquals(result.rpt.flatMap(_.hcursor.get[String]("sub").toOption), Some("u1"))
    }
  }

  test("reads the export of a resource server with its policies as Keycloak keeps them") {
    val body =
      """{"allowRemoteResourceManagement":true,"policyEnforcementMode":"PERMISSIVE","resources":[{"name":"invoice",
        |"ownerManagedAccess":false,"uris":[],"scopes":[{"name":"view"}]}],"policies":[{"name":"clerks","type":"role",
        |"logic":"POSITIVE","decisionStrategy":"UNANIMOUS","config":{"roles":"[{\"id\":\"clerk\",\"required\":false}]"}}],
        |"scopes":[{"name":"view"}],"decisionStrategy":"UNANIMOUS"}""".stripMargin
    answered(body)(_.exportSettings).map { found =>
      val server = found.fold(error => fail(error.message), identity)
      assertEquals(
        (
          server.policyEnforcementMode,
          server.resources.map(_.name),
          server.policies.map(_.config.keySet),
          server.scopes.map(_.name)
        ),
        (PolicyEnforcementMode.Permissive, List("invoice"), List(Set("roles")), List("view"))
      )
    }
  }
}
