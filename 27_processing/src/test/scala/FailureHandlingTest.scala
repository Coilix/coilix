package dev.coilix.processing

import dev.coilix.processing.FailureDecision.*
import java.io.IOException
import java.net.SocketTimeoutException
import scala.concurrent.duration.DurationInt

final class FailureHandlingTest extends munit.FunSuite {

  private val timeout = SocketTimeoutException("slow ledger")

  private val invalid = IllegalArgumentException("negative amount")

  test("restarts on every failure and stops a shard on the fifth delivery by default") {
    val handling = FailureHandling.default
    assertEquals(handling.decide(invalid, FailureStage.Process, 1), Restart)
    assertEquals(handling.decide(invalid, FailureStage.Process, 4), Restart)
    assertEquals(handling.decide(invalid, FailureStage.Process, 5), Stop)
  }

  test("takes the first rule that matches, by the type of the exception or of a cause") {
    val handling = FailureHandling
      .on[IOException](Pause(1.minute))
      .on[IllegalArgumentException](Skip)
      .otherwise(DeadLetter)
    assertEquals(handling.decide(timeout, FailureStage.Process, 1), Pause(1.minute))
    assertEquals(handling.decide(IllegalStateException("wrapped", timeout), FailureStage.Process, 1), Pause(1.minute))
    assertEquals(handling.decide(invalid, FailureStage.Process, 1), Skip)
    assertEquals(handling.decide(IllegalStateException("other"), FailureStage.Process, 1), DeadLetter)
  }

  test("matches a rule by stage and by predicate") {
    val handling = FailureHandling
      .at(FailureStage.Acknowledge)(Stop)
      .when("negative amounts")(_.getMessage.contains("negative"))(Skip)
    assertEquals(handling.decide(invalid, FailureStage.Acknowledge, 1), Stop)
    assertEquals(handling.decide(invalid, FailureStage.Process, 1), Skip)
    assertEquals(handling.decide(timeout, FailureStage.Process, 1), Restart)
  }

  test("matches a rule by the class of the error") {
    val handling = FailureHandling.on(ErrorClass.Transient)(Pause(1.second)).on(ErrorClass.Permanent)(DeadLetter)
    assertEquals(handling.decide(timeout, FailureStage.Process, 1, ErrorClass.Transient), Pause(1.second))
    assertEquals(handling.decide(timeout, FailureStage.Process, 1, ErrorClass.Permanent), DeadLetter)
    assertEquals(handling.decide(timeout, FailureStage.Process, 1), Restart)
  }

  test("passes over rules that drop elements at a stage that does not allow it") {
    val handling = FailureHandling.on[IllegalArgumentException](Skip).otherwise(DeadLetter)
    assertEquals(handling.decide(invalid, FailureStage.Acknowledge, 1), Restart)
    assertEquals(handling.decide(timeout, FailureStage.Acknowledge, 1), Restart)
  }

  test("decides about poison elements before any rule") {
    val handling = FailureHandling.on[IllegalArgumentException](Skip).poisonAfter(3)(DeadLetter)
    assertEquals(handling.decide(timeout, FailureStage.Process, 2), Restart)
    assertEquals(handling.decide(timeout, FailureStage.Process, 3), DeadLetter)
    assertEquals(handling.decide(timeout, FailureStage.Acknowledge, 3), Restart)
  }

  test("builds retries that end with another decision") {
    val backoff = Backoff.fixed(10.millis)
    assertEquals(retry(backoff).upTo(5).thenRestart, Retry(backoff, 5, Restart))
    assertEquals(retry(backoff).upTo(2).thenPause(1.second), Retry(backoff, 2, Pause(1.second)))
    assert(retry(backoff).upTo(2).thenDeadLetter.dropsElement)
    assert(!retry(backoff).upTo(2).thenStop.dropsElement)
  }

  test("reports rules that would drop elements after processing or are out of range") {
    val handling = FailureHandling
      .at(FailureStage.Acknowledge)(retry(Backoff.fixed(1.second)).upTo(3).thenSkip)
      .at(FailureStage.Prepare)(Restart)
      .on[IOException](retry(Backoff.fixed(1.second)).upTo(0).thenRestart)
      .poisonAfter(0)(Pause(0.seconds))
    assertEquals(
      handling.problems,
      List(
        "rule at Acknowledge drops the element at stage Acknowledge, where only Retry, Pause, Restart and Stop are allowed",
        "rule at Prepare handles failures of prepare, which always go through the restart policy",
        "rule java.io.IOException retries 0 times, at least 1 is needed",
        "poisonAfter(0) needs at least 1 delivery"
      )
    )
    assertEquals(FailureHandling.on[IOException](Skip).at(FailureStage.Acknowledge)(Restart).problems, Nil)
  }
}
