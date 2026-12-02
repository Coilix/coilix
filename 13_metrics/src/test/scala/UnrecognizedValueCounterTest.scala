package dev.coilix.metrics

import cats.effect.IO
import dev.coilix.common.unrecognized.UnrecognizedValue
import dev.coilix.common.unrecognized.UnrecognizedValues
import munit.CatsEffectSuite

class UnrecognizedValueCounterTest extends CatsEffectSuite {

  private def reported(names: List[String]): IO[Unit] =
    IO(names.foreach(name => UnrecognizedValues.report(UnrecognizedValue("MetricsChannel", name, "the test"))))

  test("counts each value while listening, and the values past the limit as <other>") {
    val recorded = RecordedMetrics()
    val extra    = List.tabulate(UnrecognizedValueCounter.distinctValues)(index => s"value-$index")
    UnrecognizedValueCounter.listening(recorded.provider.get(OpenTelemetryMetrics.meterName)).use { _ =>
      reported(List("pigeon", "pigeon") ++ extra)
    } *> reported(List("pigeon")) *> IO {
      val counts = recorded.longSums(UnrecognizedValueCounter.name, "value")
      assertEquals((counts("pigeon"), counts(UnrecognizedValueCounter.other)), (2L, 1L))
      assertEquals(counts.size, UnrecognizedValueCounter.distinctValues + 1)
    }
  }
}
