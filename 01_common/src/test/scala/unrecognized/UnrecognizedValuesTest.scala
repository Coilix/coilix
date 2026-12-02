package dev.coilix.common
package unrecognized

import cats.effect.IO
import java.util.concurrent.atomic.AtomicReference
import munit.CatsEffectSuite

class UnrecognizedValuesTest extends CatsEffectSuite {

  private val pigeon = UnrecognizedValue("CommonChannel", "pigeon", "the test")

  test("passes every report to the listeners while they listen") {
    val heard = AtomicReference(List.empty[UnrecognizedValue])
    val kept  = (value: UnrecognizedValue) => if (value.kind == pigeon.kind) { val _ = heard.updateAndGet(_ :+ value) }
    UnrecognizedValues.listening(kept).use { _ =>
      IO(UnrecognizedValues.report(pigeon)) *> IO(UnrecognizedValues.report(pigeon))
    } *> IO(UnrecognizedValues.report(pigeon)) *> IO(assertEquals(heard.get, List(pigeon, pigeon)))
  }
}
