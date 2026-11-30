package dev.coilix.processing

import munit.FunSuite

final class StepTest extends FunSuite {

  test("keeps a state without storing it and emits nothing") {
    val step = Step.keep(3)
    assertEquals((step.state, step.emitted, step.stored), (Some(3), Nil, false))
  }

  test("stores an updated state before emitting its results") {
    val step = Step.update(4, List("changed"))
    assertEquals((step.state, step.emitted, step.stored), (Some(4), List("changed"), true))
  }

  test("removes the state of a finished key") {
    val step = Step.done(List("closed"))
    assertEquals((step.state, step.emitted, step.stored), (None, List("closed"), true))
  }
}
