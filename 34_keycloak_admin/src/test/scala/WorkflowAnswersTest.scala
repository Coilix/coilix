package dev.coilix.keycloak.admin

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.StepStatus
import dev.coilix.keycloak.admin.model.UserId
import dev.coilix.keycloak.admin.model.Workflow
import dev.coilix.keycloak.admin.model.WorkflowConcurrency
import dev.coilix.keycloak.admin.model.WorkflowId
import dev.coilix.keycloak.admin.model.WorkflowSchedule
import dev.coilix.keycloak.admin.model.WorkflowStep
import io.circe.jawn.parse
import munit.CatsEffectSuite
import org.http4s.Status

/** Reads and writes the workflows of a realm as Keycloak 26 gives and takes them. */
final class WorkflowAnswersTest extends CatsEffectSuite {

  private def answered[A](body: String)(call: WorkflowsApi => EitherIO[KeycloakError, A]): IO[Either[KeycloakError, A]] =
    FakeKeycloak.of { case _ => FakeKeycloak.json(Status.Ok, body) }.flatMap(_.admin.flatMap(admin =>
      call(admin.realm("shop").workflows).value
    ))

  private val dormant = Workflow(
    "disable-dormant",
    on          = Some("user_created"),
    steps       = List(
      WorkflowStep("notify-user", after  = Some("30d"), settings = Map("message" -> "Sign in to keep your account")),
      WorkflowStep("disable-user", after = Some("60d"))
    ),
    condition   = Some("""has-role("mechanic")"""),
    schedule    = Some(WorkflowSchedule(Some("1d"), Some(10))),
    concurrency = Some(WorkflowConcurrency(cancelInProgress = Some("true")))
  )

  test("creates a workflow with the field names of Keycloak, asks for JSON and takes the id from Location") {
    FakeKeycloak.of { case _ => FakeKeycloak.created(s"${FakeKeycloak.base}/admin/realms/shop/workflows/w1") }.flatMap(fake =>
      fake.admin.flatMap(_.realm("shop").workflows.create(dormant.copy(id = Some(WorkflowId("old")))).value).product(
        fake.adminRequests
      )
    ).map { (created, calls) =>
      assertEquals(created, Right(WorkflowId("w1")))
      assertEquals(
        calls.map(call => parse(call.body).map(_.deepDropNullValues)),
        List(parse(
          """{"name":"disable-dormant","on":"user_created","steps":[{"uses":"notify-user","after":"30d",
            |"with":{"message":"Sign in to keep your account"}},{"uses":"disable-user","after":"60d","with":{}}],
            |"if":"has-role(\"mechanic\")","schedule":{"after":"1d","batch-size":10},"concurrency":{"cancel-in-progress":"true"},
            |"with":{}}""".stripMargin
        ))
      )
      assert(calls.head.accept.exists(_.startsWith("application/json")), calls.head.accept.toString)
    }
  }

  test("reads the workflows scheduled for a user with when their steps run") {
    val body =
      """[{"id":"w1","name":"disable-dormant","enabled":true,"on":"user_created","steps":[{"uses":"disable-user","after":"90d",
        |"scheduled-at":1803999217272,"status":"PENDING","id":"s1"}]}]""".stripMargin
    answered(body)(_.scheduled(UserId("u1"))).map(found =>
      assertEquals(
        found,
        Right(List(Workflow(
          "disable-dormant",
          on      = Some("user_created"),
          steps   =
            List(WorkflowStep("disable-user", Some("90d"), Map.empty, Some("s1"), Some(1803999217272L), Some(StepStatus.Pending))),
          enabled = Some(true),
          id      = Some(WorkflowId("w1"))
        )))
      )
    )
  }

  test("reads the problems Keycloak found in a workflow") {
    answered("""{"id":"w1","name":"broken","state":{"errors":["unknown step"]}}""")(_.get(WorkflowId("w1"))).map(found =>
      assertEquals(found.map(_.state.map(_.errors)), Right(Some(List("unknown step"))))
    )
  }
}
