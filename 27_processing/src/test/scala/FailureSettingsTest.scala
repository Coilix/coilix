package dev.coilix.processing

import com.typesafe.config.ConfigFactory
import dev.coilix.config.ConfigurationException
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.processing.FailureDecision.*
import java.io.IOException
import java.net.SocketTimeoutException
import munit.FunSuite
import scala.concurrent.duration.DurationInt

final class FailureSettingsTest extends FunSuite {

  private val loader = getClass.getClassLoader

  private val code = FailureHandling.on[IllegalArgumentException](Skip).poisonAfter(4)(Stop).otherwise(Restart)

  private def failuresOf(hocon: String): FailureSettings =
    ProcessingSettings
      .from(Environment.of(TypesafeConfigTree(ConfigFactory.parseString(hocon))))
      .of(TestProcessor.Booking)
      .failures

  private def applied(settings: FailureSettings): FailureHandling =
    settings.applyTo(code, loader).fold(problems => fail(problems.mkString("; ")), identity)

  test("keeps the failure handling of the code without configuration") {
    assertEquals(applied(failuresOf("")), code)
  }

  test("replaces the rules of the code with the configured rules in order") {
    val handling = applied(
      failuresOf(
        """coilix.processors.booking.failures.rules = [
          |  { on: java.io.IOException, stage: process,
          |    decision: { name: retry, attempts: 5, backoff: { initial: 10ms, max: 1s }, after-retries: pause, pause: 2m } },
          |  { error-class: permanent, decision: { name: dead-letter } },
          |  { stage: acknowledge, decision: { name: stop } }
          |]""".stripMargin
      )
    )
    val timeout  = SocketTimeoutException("slow")
    assertEquals(
      handling.decide(IllegalStateException("wrapped", timeout), FailureStage.Process, 1),
      Retry(Backoff(10.millis, 1.second), 5, Pause(2.minutes))
    )
    assertEquals(handling.decide(IllegalStateException("bad"), FailureStage.Process, 1, ErrorClass.Permanent), DeadLetter)
    assertEquals(handling.decide(IllegalArgumentException("bad"), FailureStage.Process, 1), Restart)
    assertEquals(handling.decide(IOException("disk"), FailureStage.Acknowledge, 1), Stop)
    assertEquals(handling.poison, code.poison)
  }

  test("replaces the poison rule and the fallback, and takes missing parts from the defaults") {
    val handling = applied(
      failuresOf(
        """coilix.processors.defaults.failures.otherwise = { name: skip }
          |coilix.processors.booking.failures.poison = { after: 2, decision: { name: dead-letter } }""".stripMargin
      )
    )
    assertEquals(handling.poison, Some(PoisonRule(2, DeadLetter)))
    assertEquals(handling.fallback, Skip)
    assertEquals(handling.rules, code.rules)
  }

  test("reports every unknown exception, a stage without rules and a retry after retries") {
    val problems = failuresOf(
      """coilix.processors.booking.failures {
        |  rules = [
        |    { on: com.example.MissingException, decision: { name: skip } },
        |    { on: java.lang.String, decision: { name: skip } },
        |    { stage: prepare, decision: { name: skip } },
        |    { decision: { name: retry, after-retries: retry } }
        |  ]
        |  otherwise = { name: Dead-Letter }
        |}""".stripMargin
    ).applyTo(code, loader).left.getOrElse(Nil)
    assertEquals(
      problems,
      List(
        "rule 1 no exception class com.example.MissingException",
        "rule 2 java.lang.String is not an exception class",
        "rule 3 has stage prepare, where no rule applies; expected process, state, emit, tick or acknowledge",
        "rule 4 has after-retries retry, expected restart, stop, skip, dead-letter or pause"
      )
    )
  }

  test("rejects unknown names of error classes, stages and decisions with the known ones") {
    def rejected(rule: String): String =
      intercept[ConfigurationException](failuresOf(s"coilix.processors.booking.failures.rules = [$rule]")).getMessage
    assert(rejected("{ error-class: flaky, decision: { name: skip } }").contains("transient, permanent, unclassified"))
    assert(rejected("{ stage: send, decision: { name: skip } }").contains("prepare, process, state, emit, tick, acknowledge"))
    assert(rejected("{ decision: { name: ignore } }").contains("restart, stop, skip, dead-letter, pause, retry"))
  }
}
